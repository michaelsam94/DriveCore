#include "drivecore/engine.h"

#include "alert_engine.h"
#include "decoder.h"
#include "drive_cycle.h"
#include "encode.h"
#include "monotonic_clock.h"
#include "spsc_ring.h"
#include "stats.h"
#include "triple_buffer.h"
#include "vehicle_model.h"
#include "virtual_bus.h"

#include <atomic>
#include <cassert>
#include <cstring>
#include <mutex>
#include <thread>
#include <utility>

#if defined(__ANDROID__)
#include <malloc.h>
#endif

namespace drivecore {
namespace {

constexpr int kTickMs = 1;
constexpr std::int64_t kResyncNs = 250LL * 1000LL * 1000LL;

[[nodiscard]] std::int64_t native_heap_bytes() noexcept {
#if defined(__ANDROID__)
    const struct mallinfo info = mallinfo();
    return static_cast<std::int64_t>(info.uordblks);
#else
    return 0;
#endif
}

}  // namespace

struct Engine::Impl {
    explicit Impl(std::uint64_t seed) : rng(seed) {
        decoder.reset();
        policy_buf.write_slot() = default_alert_policy();
        policy_buf.publish();
        publish_snapshot();
    }

    void loop(std::stop_token stop) {
        raise_sim_priority();
        timespec next = mono_now();
        while (!stop.stop_requested()) {
            const std::int64_t woke = mono_ns();
            const std::int64_t deadline =
                static_cast<std::int64_t>(next.tv_sec) * kNsPerSec + static_cast<std::int64_t>(next.tv_nsec);
            std::int64_t late = woke - deadline;
            if (late < 0) {
                late = 0;
            }
            if (late > kResyncNs) {
                resyncs.fetch_add(1, std::memory_order_relaxed);
                next = mono_now();
                late = 0;
            }
            histogram.record_ns(late);
            step();
            add_ns(next, kTickMs * 1000000LL);
            if (!stop.stop_requested()) {
                sleep_until_abs(next);
            }
        }
    }

    void step() {
        const auto mode = static_cast<RunMode>(run_mode.load(std::memory_order_acquire));
        const AlertPolicyWire policy = policy_buf.read_latest();
        alerts.set_policy(policy);
        if (mode == RunMode::VhalOnly) {
            ++time_ms;
            publish_unsupported(policy.speed_limit_mps);
            return;
        }

        StepTargets targets = cycle_buf.read_latest().sample(static_cast<float>(time_ms) / 1000.f);
        const ExternalInput ext = external_buf.read_latest();
        if (mode == RunMode::VhalDriven && ext.valid != 0) {
            targets.speed_mps = ext.speed_mps;
            targets.gear = ext.gear;
        }
        const ClimateCommand climate = climate_buf.read_latest();
        FaultState faults = fault_buf.read_latest();
        if (faults.stuck_speed && !stuck_latched) {
            stuck_hold = model.state().speed_mps;
            stuck_latched = true;
        }
        if (!faults.stuck_speed) {
            stuck_latched = false;
        }
        faults.stuck_speed_mps = stuck_hold;

        model.step(targets, climate, faults, rng, 0.001f);
        decoder.store().set_outside(model.state().outside_temp_c);

        if (!faults.bus_off) {
            encode_due(faults, policy);
        }
        DeliveredFrame delivered[8];
        const int n = bus.arbitrate(faults, rng, delivered, 8);
        const bool monitor = monitor_attached.load(std::memory_order_acquire);
        for (int i = 0; i < n; ++i) {
            CanFrame frame = delivered[i].frame;
            if (faults.crc_corrupt && (frame.id == 0x0C1 || frame.id == 0x110)) {
                apply_crc_fault(frame);
            }
            decoder.on_frame(frame, time_ms, policy);
            if (monitor) {
                CanRecord rec{};
                rec.timestamp_ns = mono_ns();
                rec.id = frame.id;
                rec.dlc = frame.dlc;
                rec.flags = frame.flags;
                rec.data = frame.data;
                if (!frames.try_push(rec)) {
                    dropped.fetch_add(1, std::memory_order_relaxed);
                }
            }
            produced.fetch_add(1, std::memory_order_relaxed);
        }
        bus.end_tick();
        decoder.refresh(time_ms, policy);

        AlertSample sample{};
        const SignalStore& store = decoder.store();
        sample.speed_mps = store.speed_mps();
        sample.long_accel_mps2 = store.long_accel();
        sample.soc_percent = store.soc_percent();
        sample.pack_temp_c = store.pack_temp();
        sample.belt_on = store.belt_on();
        sample.e2e_failed = decoder.e2e_failed();
        for (int i = 0; i < kWheelCount; ++i) {
            sample.tire_kpa[i] = store.tire_kpa(i);
            sample.door_open[i] = store.door_open(i);
        }
        for (int i = 0; i < kEcuCount; ++i) {
            sample.ecu_lost[i] = store.ecu_lost(i);
        }
        AlertEventWire events[16];
        const int ne = alerts.evaluate(sample, time_ms, events, 16);
        for (int i = 0; i < ne; ++i) {
            if (!alert_ring.try_push(events[i])) {
                alert_overflow.fetch_add(1, std::memory_order_relaxed);
                assert(false && "alert ring overflow");
            }
        }
        ++time_ms;
        ++ticks;
        publish_snapshot();
    }

    void encode_due(const FaultState& faults, const AlertPolicyWire&) {
        const auto due = [&](EcuId id) {
            const EcuTiming timing = ecu_timing(id);
            return (time_ms % static_cast<std::uint64_t>(timing.period_ms)) == static_cast<std::uint64_t>(timing.phase_ms);
        };
        const PlantState& plant = model.state();
        if (due(EcuId::Vcu) && !faults.ecu_silent[0]) {
            bus.submit(encode_vcu(plant, vcu_e2e), 0);
        }
        if (due(EcuId::Imu) && !faults.ecu_silent[1]) {
            bus.submit(encode_imu(plant, imu_e2e), 1);
        }
        if (due(EcuId::Bms) && !faults.ecu_silent[2]) {
            bus.submit(encode_bms(plant), 2);
        }
        if (due(EcuId::Hvac) && !faults.ecu_silent[3]) {
            bus.submit(encode_hvac(plant), 3);
        }
        if (due(EcuId::Tpms) && !faults.ecu_silent[4]) {
            bus.submit(encode_tpms(plant), 4);
        }
        if (due(EcuId::Body) && !faults.ecu_silent[5]) {
            bus.submit(encode_body(plant), 5);
        }
    }

    void publish_snapshot() {
        const AlertPolicyWire policy = policy_buf.read_latest();
        VehicleSnapshotWire& slot = snapshot_buf.write_slot();
        slot = decoder.store().snapshot(++sequence, static_cast<std::uint64_t>(time_ms) * 1000000ull, policy.speed_limit_mps,
                                        model.state().fuel_type);
        snapshot_buf.publish();
    }

    void publish_unsupported(float speed_limit) {
        VehicleSnapshotWire& slot = snapshot_buf.write_slot();
        slot = {};
        slot.sequence = ++sequence;
        slot.timestamp_ns = static_cast<std::uint64_t>(time_ms) * 1000000ull;
        slot.speed_limit_mps = speed_limit;
        for (int i = 0; i < kQualityCount; ++i) {
            slot.quality[i] = static_cast<std::uint8_t>(Quality::Unsupported);
        }
        snapshot_buf.publish();
    }

    std::mt19937_64 rng;
    VehicleModel model{};
    GatewayDecoder decoder{};
    AlertEngine alerts{};
    VirtualBus bus{};
    E2eProtector vcu_e2e{};
    E2eProtector imu_e2e{};
    TripleBuffer<DriveCycle> cycle_buf{};
    TripleBuffer<ExternalInput> external_buf{};
    TripleBuffer<ClimateCommand> climate_buf{};
    TripleBuffer<AlertPolicyWire> policy_buf{};
    TripleBuffer<FaultState> fault_buf{};
    TripleBuffer<VehicleSnapshotWire> snapshot_buf{};
    SpscRing<CanRecord, 4096> frames{};
    SpscRing<AlertEventWire, 256> alert_ring{};
    SpscRing<LogRecord, 128> logs{};
    LatencyHistogram histogram{};
    std::mutex control{};
    FaultState staged_faults{};
    std::atomic<int> run_mode{static_cast<int>(RunMode::Standalone)};
    std::atomic<bool> monitor_attached{false};
    std::atomic<std::uint64_t> dropped{0};
    std::atomic<std::uint64_t> produced{0};
    std::atomic<std::uint64_t> alert_overflow{0};
    std::atomic<std::uint64_t> resyncs{0};
    std::uint64_t time_ms{0};
    std::uint64_t sequence{0};
    std::uint64_t ticks{0};
    bool stuck_latched{false};
    float stuck_hold{0.f};
    std::jthread thread{};
};

Engine::Engine(std::uint64_t seed) : impl_(std::make_unique<Impl>(seed)) {}

Engine::~Engine() { stop(); }

std::unique_ptr<Engine> Engine::create(std::uint64_t seed) { return std::unique_ptr<Engine>(new Engine(seed)); }

void Engine::start() {
    if (impl_->thread.joinable()) {
        return;
    }
    impl_->thread = std::jthread([this](std::stop_token stop) { impl_->loop(stop); });
}

void Engine::stop() {
    if (!impl_->thread.joinable()) {
        return;
    }
    impl_->thread.request_stop();
    impl_->thread.join();
}

int Engine::load_scenario(const ScenarioRow* rows, int count) {
    if (rows == nullptr || count < 0) {
        return -22;
    }
    if (count > kMaxScenarioRows) {
        return -7;
    }
    std::lock_guard<std::mutex> lock(impl_->control);
    DriveCycle cycle;
    cycle.load(rows, count);
    impl_->cycle_buf.write_slot() = cycle;
    impl_->cycle_buf.publish();
    return 0;
}

void Engine::set_external_inputs(float speed_mps, int gear) {
    std::lock_guard<std::mutex> lock(impl_->control);
    ExternalInput& slot = impl_->external_buf.write_slot();
    slot.speed_mps = speed_mps;
    slot.gear = gear;
    slot.valid = 1;
    impl_->external_buf.publish();
}

void Engine::clear_external_inputs() {
    std::lock_guard<std::mutex> lock(impl_->control);
    impl_->external_buf.write_slot() = {};
    impl_->external_buf.publish();
}

void Engine::set_run_mode(int mode) { impl_->run_mode.store(mode, std::memory_order_release); }

void Engine::set_alert_policy(const AlertPolicyWire& policy) {
    std::lock_guard<std::mutex> lock(impl_->control);
    impl_->policy_buf.write_slot() = policy;
    impl_->policy_buf.publish();
}

void Engine::set_climate(float setpoint_c, int fan, int ac_on) {
    std::lock_guard<std::mutex> lock(impl_->control);
    ClimateCommand& slot = impl_->climate_buf.write_slot();
    slot.setpoint_c = setpoint_c;
    slot.fan = static_cast<std::uint8_t>(fan);
    slot.ac_on = ac_on != 0 ? 1 : 0;
    slot.valid = 1;
    impl_->climate_buf.publish();
}

void Engine::inject_fault(int type, float param) {
    std::lock_guard<std::mutex> lock(impl_->control);
    FaultState& faults = impl_->staged_faults;
    switch (static_cast<FaultType>(type)) {
        case FaultType::Clear:
            faults = {};
            break;
        case FaultType::EcuSilent: {
            const int ecu = static_cast<int>(param);
            if (ecu < 0) {
                for (int i = 0; i < kEcuCount; ++i) {
                    faults.ecu_silent[i] = false;
                }
            } else if (ecu < kEcuCount) {
                faults.ecu_silent[ecu] = true;
            }
            break;
        }
        case FaultType::BusOff:
            faults.bus_off = param > 0.f;
            break;
        case FaultType::CrcCorrupt:
            faults.crc_corrupt = param > 0.f;
            break;
        case FaultType::StuckSignal:
            faults.stuck_speed = param >= 0.f;
            break;
        case FaultType::FrameDrop:
            faults.drop_probability = param > 0.f ? param : 0.f;
            break;
    }
    impl_->fault_buf.write_slot() = faults;
    impl_->fault_buf.publish();
}

void Engine::set_monitor_attached(bool attached) { impl_->monitor_attached.store(attached, std::memory_order_release); }

std::uint64_t Engine::read_snapshot(VehicleSnapshotWire& out) {
    out = impl_->snapshot_buf.read_latest();
    return out.sequence;
}

int Engine::drain_frames(CanRecord* dst, int max) {
    int n = 0;
    while (n < max && impl_->frames.try_pop(dst[n])) {
        ++n;
    }
    return n;
}

int Engine::drain_alerts(AlertEventWire* dst, int max) {
    int n = 0;
    while (n < max && impl_->alert_ring.try_pop(dst[n])) {
        ++n;
    }
    return n;
}

int Engine::drain_logs(char* dst, int dst_bytes, int max_records) {
    if (dst == nullptr || dst_bytes < kLogTextBytes || max_records <= 0) {
        return 0;
    }
    const int limit = dst_bytes / kLogTextBytes;
    const int cap = limit < max_records ? limit : max_records;
    int n = 0;
    LogRecord rec{};
    while (n < cap && impl_->logs.try_pop(rec)) {
        std::memcpy(dst + static_cast<std::size_t>(n) * kLogTextBytes, rec.text.data(), kLogTextBytes);
        ++n;
    }
    return n;
}

void Engine::read_stats(std::int64_t* dst, int n) {
    if (dst == nullptr || n < kStatsCount) {
        return;
    }
    for (int i = 0; i < n; ++i) {
        dst[i] = 0;
    }
    dst[static_cast<int>(StatSlot::TickP50Us)] = static_cast<std::int64_t>(impl_->histogram.percentile_us(50));
    dst[static_cast<int>(StatSlot::TickP99Us)] = static_cast<std::int64_t>(impl_->histogram.percentile_us(99));
    dst[static_cast<int>(StatSlot::TickMaxUs)] = static_cast<std::int64_t>(impl_->histogram.max_us());
    dst[static_cast<int>(StatSlot::DroppedFrames)] = static_cast<std::int64_t>(impl_->dropped.load(std::memory_order_relaxed));
    const std::size_t fill = impl_->frames.size_approx();
    dst[static_cast<int>(StatSlot::FrameRingFillPermille)] = static_cast<std::int64_t>((fill * 1000) / 4096);
    const std::size_t alerts = impl_->alert_ring.size_approx();
    dst[static_cast<int>(StatSlot::AlertRingFillPermille)] = static_cast<std::int64_t>((alerts * 1000) / 256);
    dst[static_cast<int>(StatSlot::ProducedFrames)] = static_cast<std::int64_t>(impl_->produced.load(std::memory_order_relaxed));
    dst[static_cast<int>(StatSlot::SnapshotSequence)] = static_cast<std::int64_t>(impl_->sequence);
    dst[static_cast<int>(StatSlot::NativeHeapBytes)] = native_heap_bytes();
    dst[static_cast<int>(StatSlot::TickCount)] = static_cast<std::int64_t>(impl_->ticks);
    dst[static_cast<int>(StatSlot::BusLoadPermille)] = impl_->bus.load_permille();
    dst[static_cast<int>(StatSlot::FramesPerSec)] = impl_->bus.frames_per_sec();
    dst[static_cast<int>(StatSlot::AlertOverflows)] =
        static_cast<std::int64_t>(impl_->alert_overflow.load(std::memory_order_relaxed));
    dst[static_cast<int>(StatSlot::DeadlineResyncs)] = static_cast<std::int64_t>(impl_->resyncs.load(std::memory_order_relaxed));
    dst[static_cast<int>(StatSlot::MonitorAttached)] = impl_->monitor_attached.load(std::memory_order_relaxed) ? 1 : 0;
    dst[static_cast<int>(StatSlot::RunMode)] = impl_->run_mode.load(std::memory_order_relaxed);
}

void Engine::advance_for_test(int ticks) {
    if (impl_->thread.joinable() || ticks <= 0) {
        return;
    }
    for (int i = 0; i < ticks; ++i) {
        impl_->step();
    }
}

}  // namespace drivecore
