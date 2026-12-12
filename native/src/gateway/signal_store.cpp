#include "signal_store.h"

namespace drivecore {
namespace {

constexpr int kEcuPeriodMs[kEcuCount] = {10, 10, 100, 500, 1000, 200};

}  // namespace

void SignalStore::reset() noexcept {
    *this = SignalStore{};
    for (int i = 0; i < kQualityCount; ++i) {
        quality_[i] = Quality::Invalid;
    }
}

void SignalStore::note(int slot, std::uint64_t time_ms) noexcept {
    slot_ms_[slot] = time_ms;
    slot_seen_[slot] = true;
    quality_[slot] = Quality::Good;
}

void SignalStore::mark_ecu(int ecu, std::uint64_t time_ms) noexcept {
    if (ecu < 0 || ecu >= kEcuCount) {
        return;
    }
    ecu_ms_[ecu] = time_ms;
    ecu_seen_[ecu] = true;
}

void SignalStore::set_speed(float mps, std::uint64_t time_ms) noexcept {
    speed_mps_ = mps;
    note(static_cast<int>(SignalSlot::Speed), time_ms);
}

void SignalStore::set_powertrain(float rpm, int gear, std::uint64_t time_ms) noexcept {
    rpm_ = rpm;
    gear_ = gear;
    note(static_cast<int>(SignalSlot::Rpm), time_ms);
    note(static_cast<int>(SignalSlot::Gear), time_ms);
}

void SignalStore::set_imu(float long_accel, float lat_accel, std::uint64_t time_ms) noexcept {
    long_accel_ = long_accel;
    lat_accel_ = lat_accel;
    note(static_cast<int>(SignalSlot::LongAccel), time_ms);
    note(static_cast<int>(SignalSlot::LatAccel), time_ms);
}

void SignalStore::set_battery(float soc_percent, float volts, float amps, float temp_c, std::uint64_t time_ms) noexcept {
    soc_ = soc_percent;
    volts_ = volts;
    amps_ = amps;
    pack_temp_ = temp_c;
    note(static_cast<int>(SignalSlot::Soc), time_ms);
    note(static_cast<int>(SignalSlot::PackVoltage), time_ms);
    note(static_cast<int>(SignalSlot::PackCurrent), time_ms);
    note(static_cast<int>(SignalSlot::PackTemp), time_ms);
    note(static_cast<int>(SignalSlot::Power), time_ms);
    note(static_cast<int>(SignalSlot::Range), time_ms);
}

void SignalStore::set_climate(float cabin, float setpoint, int fan, bool ac, std::uint64_t time_ms) noexcept {
    cabin_ = cabin;
    setpoint_ = setpoint;
    fan_ = fan;
    ac_ = ac;
    note(static_cast<int>(SignalSlot::Cabin), time_ms);
    note(static_cast<int>(SignalSlot::Setpoint), time_ms);
}

void SignalStore::set_tires(const float kpa[4], const float temp_c[4], std::uint64_t time_ms) noexcept {
    for (int i = 0; i < kWheelCount; ++i) {
        tire_kpa_[i] = kpa[i];
        tire_temp_[i] = temp_c[i];
    }
    note(static_cast<int>(SignalSlot::Tires), time_ms);
}

void SignalStore::set_body(const bool doors[4], bool belt_on, bool park, std::uint64_t time_ms) noexcept {
    for (int i = 0; i < kWheelCount; ++i) {
        doors_[i] = doors[i];
    }
    belt_on_ = belt_on;
    park_ = park;
    note(static_cast<int>(SignalSlot::Body), time_ms);
}

void SignalStore::refresh_staleness(std::uint64_t time_ms, std::uint32_t lost_factor, std::uint32_t clear_ms) noexcept {
    for (int ecu = 0; ecu < kEcuCount; ++ecu) {
        const std::uint64_t limit = static_cast<std::uint64_t>(kEcuPeriodMs[ecu]) * static_cast<std::uint64_t>(lost_factor);
        const bool timed_out = !ecu_seen_[ecu] ? time_ms >= limit : (time_ms - ecu_ms_[ecu]) > limit;
        if (timed_out) {
            ecu_lost_[ecu] = true;
            ecu_healthy_ms_[ecu] = 0;
        } else if (ecu_seen_[ecu] && ecu_lost_[ecu]) {
            ecu_healthy_ms_[ecu] += 1;
            if (ecu_healthy_ms_[ecu] >= static_cast<int>(clear_ms)) {
                ecu_lost_[ecu] = false;
            }
        }
    }
    const int slots_by_ecu[kEcuCount] = {
        static_cast<int>(SignalSlot::Speed), static_cast<int>(SignalSlot::LongAccel),
        static_cast<int>(SignalSlot::Soc),   static_cast<int>(SignalSlot::Cabin),
        static_cast<int>(SignalSlot::Tires), static_cast<int>(SignalSlot::Body),
    };
    for (int ecu = 0; ecu < kEcuCount; ++ecu) {
        const int slot = slots_by_ecu[ecu];
        if (ecu_lost_[ecu]) {
            quality_[slot] = slot_seen_[slot] ? Quality::Stale : Quality::Invalid;
        }
    }
}

VehicleSnapshotWire SignalStore::snapshot(std::uint64_t sequence, std::uint64_t timestamp_ns, float speed_limit_mps,
                                         int fuel_type) const noexcept {
    VehicleSnapshotWire out{};
    out.sequence = sequence;
    out.timestamp_ns = timestamp_ns;
    out.speed_mps = speed_mps_;
    out.speed_limit_mps = speed_limit_mps;
    out.gear = gear_;
    out.soc_percent = soc_;
    out.range_m = (soc_ / 100.f) * (75000.f / 155.f) * 1000.f;
    out.power_kw = (volts_ * amps_) / 1000.f;
    out.motor_rpm = rpm_;
    out.long_accel_mps2 = long_accel_;
    out.lat_accel_mps2 = lat_accel_;
    out.pack_voltage_v = volts_;
    out.pack_current_a = amps_;
    out.pack_temp_c = pack_temp_;
    out.cabin_temp_c = cabin_;
    out.setpoint_c = setpoint_;
    out.outside_temp_c = outside_;
    out.fan_level = static_cast<std::uint8_t>(fan_);
    out.ac_on = ac_ ? 1 : 0;
    out.driver_belt_on = belt_on_ ? 1 : 0;
    out.park_brake_on = park_ ? 1 : 0;
    for (int i = 0; i < kWheelCount; ++i) {
        out.door_open[i] = doors_[i] ? 1 : 0;
        out.tire_pressure_kpa[i] = tire_kpa_[i];
        out.tire_temp_c[i] = tire_temp_[i];
    }
    for (int i = 0; i < kQualityCount; ++i) {
        out.quality[i] = static_cast<std::uint8_t>(quality_[i]);
    }
    out.fuel_type = static_cast<std::uint8_t>(fuel_type);
    return out;
}

}  // namespace drivecore
