#pragma once

#include "drivecore/wire.h"

namespace drivecore {

struct AlertSample {
    float speed_mps;
    float long_accel_mps2;
    float soc_percent;
    float pack_temp_c;
    float tire_kpa[kWheelCount];
    bool door_open[kWheelCount];
    bool belt_on;
    bool ecu_lost[kEcuCount];
    bool e2e_failed;
};

class AlertEngine {
   public:
    void set_policy(const AlertPolicyWire& policy) noexcept { policy_ = policy; }
    [[nodiscard]] const AlertPolicyWire& policy() const noexcept { return policy_; }

    // Writes zero or more edge events. Returns the number written. Caller must size `out`.
    int evaluate(const AlertSample& sample, std::uint64_t time_ms, AlertEventWire* out, int max_out) noexcept;

   private:
    struct Latch {
        bool active{false};
        int pending_ms{0};
        int clear_ms{0};
        bool armed{true};
    };

    void edge(AlertEventWire* out, int max_out, int& count, std::uint64_t time_ms, AlertType type, Severity severity,
              bool raise, bool clear, Latch& latch, float value, float threshold, std::uint16_t aux) noexcept;

    AlertPolicyWire policy_{default_alert_policy()};
    Latch overspeed_{};
    Latch tire_low_[kWheelCount]{};
    Latch tire_crit_[kWheelCount]{};
    Latch soc_low_{};
    Latch soc_crit_{};
    Latch batt_warn_{};
    Latch batt_crit_{};
    Latch harsh_{};
    Latch door_{};
    Latch belt_{};
    Latch lost_[kEcuCount]{};
    Latch e2e_{};
    float tire_hist_[kWheelCount][12]{};
    int hist_count_{0};
    int hist_cursor_{0};
    int ms_since_sample_{0};
};

}  // namespace drivecore
