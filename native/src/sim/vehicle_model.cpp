#include "vehicle_model.h"

#include <algorithm>
#include <cmath>

namespace drivecore {
namespace {

constexpr float kG = 9.80665f;
constexpr float kRho = 1.225f;
constexpr float kMass = 1900.f;
constexpr float kCd = 0.23f;
constexpr float kArea = 2.22f;
constexpr float kCrr = 0.008f;
constexpr float kRadius = 0.34f;
constexpr float kRatio = 9.2f;
constexpr float kMaxDriveN = 6500.f;
constexpr float kMaxRegenN = 3500.f;
constexpr float kPackV = 396.f;
constexpr float kPackR = 0.05f;
constexpr float kCapacityWh = 75000.f;
constexpr float kThermalMass = 80000.f;
constexpr float kCooling = 30.f;
constexpr float kWhPerKm = 155.f;
constexpr float kKp = 1.6f;
constexpr float kKi = 0.35f;

[[nodiscard]] float noise(std::mt19937_64& rng, float amplitude) noexcept {
    const std::uint64_t draw = rng();
    const double unit = static_cast<double>(draw >> 11) / static_cast<double>(1ull << 53);
    return static_cast<float>((unit * 2.0 - 1.0) * static_cast<double>(amplitude));
}

}  // namespace

void VehicleModel::step(const StepTargets& targets, const ClimateCommand& climate, const FaultState& faults,
                        std::mt19937_64& rng, float dt_s) noexcept {
    state_.gear = targets.gear;
    state_.outside_temp_c = targets.ambient_c;
    if (climate.valid != 0) {
        state_.setpoint_c = climate.setpoint_c;
        state_.fan = static_cast<int>(climate.fan);
        state_.ac_on = climate.ac_on != 0;
    }

    const bool leak = (targets.events & kEventTireLeak) != 0u;
    const bool thermal = (targets.events & kEventThermal) != 0u;
    const bool door = (targets.events & kEventDoorAjar) != 0u;
    const bool belt_off = (targets.events & kEventBeltOff) != 0u;

    float target = targets.speed_mps;
    if (state_.gear == static_cast<int>(Gear::Reverse)) {
        target = -std::fabs(target);
    } else if (state_.gear == static_cast<int>(Gear::Park) || state_.gear == static_cast<int>(Gear::Neutral)) {
        target = 0.f;
    } else {
        target = std::fabs(target);
    }

    if (!faults.stuck_speed) {
        const float error = target - state_.speed_mps;
        speed_integ_ = std::clamp(speed_integ_ + error * dt_s, -8.f, 8.f);
        const float accel_cmd = std::clamp(kKp * error + kKi * speed_integ_, -3.2f, 3.2f);
        float force = std::clamp(accel_cmd * kMass, -kMaxRegenN, kMaxDriveN);
        const float cmd = force / kMaxDriveN;
        if (state_.gear == static_cast<int>(Gear::Park) || state_.gear == static_cast<int>(Gear::Neutral)) {
            force = 0.f;
            if (std::fabs(state_.speed_mps) > 0.05f) {
                force = state_.speed_mps > 0.f ? -kMaxRegenN : kMaxRegenN;
            }
        }
        const float theta = std::atan(targets.grade_pct / 100.f);
        const float drag = 0.5f * kRho * kCd * kArea * state_.speed_mps * std::fabs(state_.speed_mps);
        const float roll_sign = std::fabs(state_.speed_mps) < 0.05f ? 0.f : (state_.speed_mps > 0.f ? 1.f : -1.f);
        const float roll = kCrr * kMass * kG * roll_sign;
        const float grade = kMass * kG * std::sin(theta);
        const float net = force - drag - roll - grade;
        const float accel = net / kMass;
        state_.long_accel_mps2 = accel;
        state_.speed_mps += accel * dt_s;
        if (state_.gear != static_cast<int>(Gear::Reverse) && state_.speed_mps < 0.f) {
            state_.speed_mps = 0.f;
        }
        if (state_.gear == static_cast<int>(Gear::Reverse) && state_.speed_mps > 0.f) {
            state_.speed_mps = 0.f;
        }
        const float mech_w = force * state_.speed_mps;
        state_.power_kw = mech_w / 1000.f;
        state_.pack_voltage_v = kPackV;
        state_.pack_current_a = mech_w / kPackV;
        const float heat = state_.pack_current_a * state_.pack_current_a * kPackR;
        const float extra = thermal ? 40000.f : 0.f;
        const float soc_w = mech_w + heat;
        state_.soc -= (soc_w * dt_s) / (kCapacityWh * 3600.f);
        state_.soc = std::clamp(state_.soc, 0.f, 1.f);
        const float cool = kCooling * (state_.pack_temp_c - state_.outside_temp_c);
        state_.pack_temp_c += ((heat + extra - cool) * dt_s) / kThermalMass;
        state_.accel_pedal_pct = std::clamp(cmd, 0.f, 1.f) * 100.f;
        state_.brake_pressed = cmd < -0.05f || state_.gear == static_cast<int>(Gear::Park);
        state_.park_brake = state_.gear == static_cast<int>(Gear::Park) && std::fabs(state_.speed_mps) < 0.2f;
    } else {
        state_.speed_mps = faults.stuck_speed_mps;
        state_.long_accel_mps2 = 0.f;
        state_.power_kw = 0.f;
        state_.pack_current_a = 0.f;
    }

    const float omega = state_.speed_mps / kRadius;
    state_.motor_rpm = std::fabs(omega) * kRatio * 60.f / (2.f * 3.14159265f);
    if (state_.fuel_type == static_cast<int>(FuelProfile::Ice)) {
        state_.motor_rpm *= 0.35f;
    }
    state_.range_m = (state_.soc * kCapacityWh / kWhPerKm) * 1000.f;
    state_.lat_accel_mps2 = noise(rng, 0.02f);
    state_.long_accel_mps2 += noise(rng, 0.01f);

    const float cabin_target = state_.ac_on ? state_.setpoint_c : state_.outside_temp_c;
    const float cabin_tau = 25.f / static_cast<float>(std::max(state_.fan, 1));
    state_.cabin_temp_c += (cabin_target - state_.cabin_temp_c) * (dt_s / cabin_tau);

    const float leak_rate = leak ? 0.5f : 0.f;
    for (int i = 0; i < kWheelCount; ++i) {
        state_.tire_kpa[i] = std::max(0.f, state_.tire_kpa[i] - leak_rate * dt_s);
        state_.tire_temp_c[i] = 28.f + std::fabs(state_.speed_mps) * 0.15f + noise(rng, 0.05f);
        state_.door_open[i] = door && (i == 0);
    }
    state_.driver_belt_on = !belt_off;
}

}  // namespace drivecore
