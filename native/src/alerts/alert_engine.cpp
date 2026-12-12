#include "alert_engine.h"

namespace drivecore {
namespace {

constexpr std::uint64_t kMsToNs = 1000000ull;

}  // namespace

void AlertEngine::edge(AlertEventWire* out, int max_out, int& count, std::uint64_t time_ms, AlertType type,
                       Severity severity, bool raise, bool clear, Latch& latch, float value, float threshold,
                       std::uint16_t aux) noexcept {
    if (raise && !latch.active) {
        latch.active = true;
        if (count < max_out) {
            AlertEventWire event{};
            event.timestamp_ns = time_ms * kMsToNs;
            event.type = static_cast<std::uint32_t>(type);
            event.severity = static_cast<std::uint8_t>(severity);
            event.phase = static_cast<std::uint8_t>(AlertPhase::Raised);
            event.aux = aux;
            event.value = value;
            event.threshold = threshold;
            out[count++] = event;
        }
    } else if (clear && latch.active) {
        latch.active = false;
        if (count < max_out) {
            AlertEventWire event{};
            event.timestamp_ns = time_ms * kMsToNs;
            event.type = static_cast<std::uint32_t>(type);
            event.severity = static_cast<std::uint8_t>(severity);
            event.phase = static_cast<std::uint8_t>(AlertPhase::Cleared);
            event.aux = aux;
            event.value = value;
            event.threshold = threshold;
            out[count++] = event;
        }
    }
}

int AlertEngine::evaluate(const AlertSample& sample, std::uint64_t time_ms, AlertEventWire* out, int max_out) noexcept {
    int count = 0;
    const AlertPolicyWire& p = policy_;

    const bool over = sample.speed_mps > p.speed_limit_mps * p.overspeed_factor;
    if (over) {
        overspeed_.pending_ms += 1;
        overspeed_.clear_ms = 0;
    } else {
        overspeed_.pending_ms = 0;
    }
    const bool under_limit = sample.speed_mps < p.speed_limit_mps;
    if (under_limit) {
        overspeed_.clear_ms += 1;
    } else {
        overspeed_.clear_ms = 0;
    }
    edge(out, max_out, count, time_ms, AlertType::Overspeed, Severity::Warning,
         overspeed_.pending_ms >= static_cast<int>(p.overspeed_raise_ms),
         overspeed_.clear_ms >= static_cast<int>(p.overspeed_clear_ms), overspeed_, sample.speed_mps * 3.6f,
         p.speed_limit_mps * 3.6f, 0);

    ms_since_sample_ += 1;
    if (ms_since_sample_ >= 1000) {
        ms_since_sample_ = 0;
        for (int i = 0; i < kWheelCount; ++i) {
            tire_hist_[i][hist_cursor_] = sample.tire_kpa[i];
        }
        hist_cursor_ = (hist_cursor_ + 1) % 12;
        if (hist_count_ < 12) {
            ++hist_count_;
        }
    }

    for (int i = 0; i < kWheelCount; ++i) {
        float rate = 0.f;
        if (hist_count_ >= 2) {
            const int oldest = hist_count_ < 12 ? 0 : hist_cursor_;
            const int newest = (hist_cursor_ + 11) % 12;
            const float delta = tire_hist_[i][oldest] - tire_hist_[i][newest];
            const float minutes = static_cast<float>(hist_count_ - 1) / 60.f;
            if (minutes > 0.f && delta > 0.f) {
                rate = delta / minutes;
            }
        }
        const bool crit = sample.tire_kpa[i] < p.tire_critical_kpa || rate > p.tire_rapid_kpa_per_min;
        const bool crit_clear = sample.tire_kpa[i] > p.tire_critical_clear_kpa && rate <= p.tire_rapid_kpa_per_min;
        edge(out, max_out, count, time_ms, AlertType::TireCritical, Severity::Critical, crit, crit_clear, tire_crit_[i],
             sample.tire_kpa[i], p.tire_critical_kpa, static_cast<std::uint16_t>(i));

        const bool low = !tire_crit_[i].active && sample.tire_kpa[i] < p.tire_low_kpa;
        const bool low_clear = sample.tire_kpa[i] > p.tire_low_clear_kpa || tire_crit_[i].active;
        edge(out, max_out, count, time_ms, AlertType::TireLow, Severity::Warning, low, low_clear, tire_low_[i],
             sample.tire_kpa[i], p.tire_low_kpa, static_cast<std::uint16_t>(i));
    }

    edge(out, max_out, count, time_ms, AlertType::SocCritical, Severity::Critical, sample.soc_percent < p.soc_crit_percent,
         sample.soc_percent > p.soc_crit_clear_percent, soc_crit_, sample.soc_percent, p.soc_crit_percent, 0);
    edge(out, max_out, count, time_ms, AlertType::SocLow, Severity::Warning,
         !soc_crit_.active && sample.soc_percent < p.soc_warn_percent, sample.soc_percent > p.soc_warn_clear_percent, soc_low_,
         sample.soc_percent, p.soc_warn_percent, 0);

    edge(out, max_out, count, time_ms, AlertType::BatteryCritical, Severity::Critical, sample.pack_temp_c > p.batt_crit_c,
         sample.pack_temp_c < p.batt_crit_clear_c, batt_crit_, sample.pack_temp_c, p.batt_crit_c, 0);
    edge(out, max_out, count, time_ms, AlertType::BatteryWarn, Severity::Warning,
         !batt_crit_.active && sample.pack_temp_c > p.batt_warn_c, sample.pack_temp_c < p.batt_warn_clear_c, batt_warn_,
         sample.pack_temp_c, p.batt_warn_c, 0);

    const bool braking = sample.long_accel_mps2 < -p.harsh_brake_mps2;
    if (braking) {
        harsh_.pending_ms += 1;
    } else {
        harsh_.pending_ms = 0;
        harsh_.armed = true;
    }
    const bool harsh_raise = harsh_.armed && harsh_.pending_ms >= static_cast<int>(p.harsh_brake_ms);
    if (harsh_raise) {
        harsh_.armed = false;
    }
    edge(out, max_out, count, time_ms, AlertType::HarshBrake, Severity::Info, harsh_raise, false, harsh_,
         -sample.long_accel_mps2, p.harsh_brake_mps2, 0);
    if (harsh_raise) {
        harsh_.active = false;
    }

    bool any_door = false;
    for (int i = 0; i < kWheelCount; ++i) {
        any_door = any_door || sample.door_open[i];
    }
    edge(out, max_out, count, time_ms, AlertType::DoorOpenMoving, Severity::Critical,
         any_door && sample.speed_mps > p.door_raise_mps, !any_door || sample.speed_mps < p.door_clear_mps, door_,
         sample.speed_mps * 3.6f, p.door_raise_mps * 3.6f, 0);

    edge(out, max_out, count, time_ms, AlertType::Seatbelt, Severity::Warning, !sample.belt_on && sample.speed_mps > p.belt_raise_mps,
         sample.belt_on, belt_, sample.speed_mps * 3.6f, p.belt_raise_mps * 3.6f, 0);

    for (int i = 0; i < kEcuCount; ++i) {
        edge(out, max_out, count, time_ms, AlertType::SignalLost, Severity::Warning, sample.ecu_lost[i], !sample.ecu_lost[i],
             lost_[i], static_cast<float>(i), 0.f, static_cast<std::uint16_t>(i));
    }

    edge(out, max_out, count, time_ms, AlertType::E2eFailure, Severity::Warning, sample.e2e_failed, !sample.e2e_failed, e2e_,
         sample.e2e_failed ? 1.f : 0.f, static_cast<float>(p.e2e_fail_streak), 0);
    return count;
}

}  // namespace drivecore
