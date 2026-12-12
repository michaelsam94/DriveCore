#pragma once

#include "drivecore/wire.h"

#include <cstdint>

namespace drivecore {

class SignalStore {
   public:
    void reset() noexcept;
    void mark_ecu(int ecu, std::uint64_t time_ms) noexcept;
    void set_speed(float mps, std::uint64_t time_ms) noexcept;
    void set_powertrain(float rpm, int gear, std::uint64_t time_ms) noexcept;
    void set_imu(float long_accel, float lat_accel, std::uint64_t time_ms) noexcept;
    void set_outside(float ambient_c) noexcept { outside_ = ambient_c; }
    void set_battery(float soc_percent, float volts, float amps, float temp_c, std::uint64_t time_ms) noexcept;
    void set_climate(float cabin, float setpoint, int fan, bool ac, std::uint64_t time_ms) noexcept;
    void set_tires(const float kpa[4], const float temp_c[4], std::uint64_t time_ms) noexcept;
    void set_body(const bool doors[4], bool belt_on, bool park, std::uint64_t time_ms) noexcept;
    void refresh_staleness(std::uint64_t time_ms, std::uint32_t lost_factor, std::uint32_t clear_ms) noexcept;

    [[nodiscard]] VehicleSnapshotWire snapshot(std::uint64_t sequence, std::uint64_t timestamp_ns, float speed_limit_mps,
                                               int fuel_type) const noexcept;

    [[nodiscard]] float speed_mps() const noexcept { return speed_mps_; }
    [[nodiscard]] float long_accel() const noexcept { return long_accel_; }
    [[nodiscard]] float soc_percent() const noexcept { return soc_; }
    [[nodiscard]] float pack_temp() const noexcept { return pack_temp_; }
    [[nodiscard]] float tire_kpa(int index) const noexcept { return tire_kpa_[index]; }
    [[nodiscard]] bool door_open(int index) const noexcept { return doors_[index]; }
    [[nodiscard]] bool belt_on() const noexcept { return belt_on_; }
    [[nodiscard]] bool ecu_lost(int ecu) const noexcept { return ecu_lost_[ecu]; }
    [[nodiscard]] int gear() const noexcept { return gear_; }

   private:
    void note(int slot, std::uint64_t time_ms) noexcept;

    float speed_mps_{0.f};
    float rpm_{0.f};
    int gear_{0};
    float long_accel_{0.f};
    float lat_accel_{0.f};
    float soc_{0.f};
    float volts_{0.f};
    float amps_{0.f};
    float pack_temp_{0.f};
    float outside_{20.f};
    float cabin_{0.f};
    float setpoint_{21.f};
    int fan_{0};
    bool ac_{false};
    float tire_kpa_[kWheelCount]{};
    float tire_temp_[kWheelCount]{};
    bool doors_[kWheelCount]{};
    bool belt_on_{true};
    bool park_{true};
    std::uint64_t slot_ms_[kQualityCount]{};
    std::uint64_t ecu_ms_[kEcuCount]{};
    bool slot_seen_[kQualityCount]{};
    bool ecu_seen_[kEcuCount]{};
    bool ecu_lost_[kEcuCount]{};
    int ecu_healthy_ms_[kEcuCount]{};
    Quality quality_[kQualityCount]{};
};

}  // namespace drivecore
