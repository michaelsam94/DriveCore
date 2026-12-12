#pragma once

#include "drivecore/wire.h"

#include <cstdint>
#include <random>

namespace drivecore {

struct PlantState {
    float speed_mps{0.f};
    float power_kw{0.f};
    float motor_rpm{0.f};
    float soc{0.80f};
    float pack_voltage_v{396.f};
    float pack_current_a{0.f};
    float pack_temp_c{28.f};
    float long_accel_mps2{0.f};
    float lat_accel_mps2{0.f};
    float cabin_temp_c{22.f};
    float setpoint_c{21.f};
    float outside_temp_c{20.f};
    int fan{2};
    bool ac_on{true};
    int gear{static_cast<int>(Gear::Park)};
    float tire_kpa[kWheelCount]{240.f, 240.f, 240.f, 240.f};
    float tire_temp_c[kWheelCount]{30.f, 30.f, 30.f, 30.f};
    bool door_open[kWheelCount]{};
    bool driver_belt_on{true};
    bool park_brake{true};
    bool brake_pressed{false};
    float accel_pedal_pct{0.f};
    int fuel_type{static_cast<int>(FuelProfile::Bev)};
    float range_m{0.f};
};

struct StepTargets {
    float speed_mps{0.f};
    int gear{static_cast<int>(Gear::Park)};
    float grade_pct{0.f};
    float ambient_c{20.f};
    std::uint32_t events{0};
};

struct FaultState {
    bool bus_off{false};
    bool ecu_silent[kEcuCount]{};
    bool crc_corrupt{false};
    bool stuck_speed{false};
    float stuck_speed_mps{0.f};
    float drop_probability{0.f};
};

class VehicleModel {
   public:
    [[nodiscard]] const PlantState& state() const noexcept { return state_; }
    PlantState& state() noexcept { return state_; }

    void step(const StepTargets& targets, const ClimateCommand& climate, const FaultState& faults,
              std::mt19937_64& rng, float dt_s) noexcept;

   private:
    PlantState state_{};
    float speed_integ_{0.f};
};

}  // namespace drivecore
