#include "encode.h"

#include "dbc_codec.h"

namespace drivecore {
namespace {

void corrupt_crc(CanFrame& frame) noexcept {
    frame.data[7] = static_cast<std::uint8_t>(frame.data[7] ^ 0x01u);
    frame.flags = static_cast<std::uint8_t>(frame.flags | kFlagE2eFail);
}

}  // namespace

CanFrame encode_vcu(const PlantState& plant, E2eProtector& e2e) noexcept {
    CanFrame frame{};
    frame.id = 0x0C1;
    frame.dlc = 8;
    const SignalSpec speed{0, 16, true, false, 0.01, 0.0};
    const SignalSpec rpm{16, 16, true, true, 1.0, 0.0};
    const SignalSpec gear{32, 4, true, false, 1.0, 0.0};
    const SignalSpec pedal{36, 8, true, false, 0.4, 0.0};
    const SignalSpec brake{44, 1, true, false, 1.0, 0.0};
    (void)pack_signal(frame.data.data(), speed, std::fabs(plant.speed_mps) * 3.6);
    const float signed_rpm = plant.gear == static_cast<int>(Gear::Reverse) ? -plant.motor_rpm : plant.motor_rpm;
    (void)pack_signal(frame.data.data(), rpm, signed_rpm);
    (void)pack_signal(frame.data.data(), gear, static_cast<double>(plant.gear));
    (void)pack_signal(frame.data.data(), pedal, plant.accel_pedal_pct);
    (void)pack_signal(frame.data.data(), brake, plant.brake_pressed ? 1.0 : 0.0);
    e2e_seal(frame.data.data(), e2e);
    return frame;
}

CanFrame encode_imu(const PlantState& plant, E2eProtector& e2e) noexcept {
    CanFrame frame{};
    frame.id = 0x110;
    frame.dlc = 8;
    const SignalSpec longitudinal{0, 16, true, true, 0.01, 0.0};
    const SignalSpec lateral{16, 16, true, true, 0.01, 0.0};
    (void)pack_signal(frame.data.data(), longitudinal, plant.long_accel_mps2);
    (void)pack_signal(frame.data.data(), lateral, plant.lat_accel_mps2);
    e2e_seal(frame.data.data(), e2e);
    return frame;
}

CanFrame encode_bms(const PlantState& plant) noexcept {
    CanFrame frame{};
    frame.id = 0x1A0;
    frame.dlc = 8;
    const SignalSpec soc{0, 10, true, false, 0.1, 0.0};
    const SignalSpec voltage{10, 16, true, false, 0.1, 0.0};
    const SignalSpec current{26, 16, true, true, 0.1, 0.0};
    const SignalSpec temp{42, 8, true, false, 1.0, -40.0};
    (void)pack_signal(frame.data.data(), soc, static_cast<double>(plant.soc) * 100.0);
    (void)pack_signal(frame.data.data(), voltage, plant.pack_voltage_v);
    (void)pack_signal(frame.data.data(), current, plant.pack_current_a);
    (void)pack_signal(frame.data.data(), temp, plant.pack_temp_c);
    return frame;
}

CanFrame encode_hvac(const PlantState& plant) noexcept {
    CanFrame frame{};
    frame.id = 0x2F0;
    frame.dlc = 8;
    const SignalSpec cabin{0, 8, true, false, 0.5, -40.0};
    const SignalSpec set{8, 8, true, false, 0.5, -40.0};
    const SignalSpec fan{16, 4, true, false, 1.0, 0.0};
    const SignalSpec ac{20, 1, true, false, 1.0, 0.0};
    (void)pack_signal(frame.data.data(), cabin, plant.cabin_temp_c);
    (void)pack_signal(frame.data.data(), set, plant.setpoint_c);
    (void)pack_signal(frame.data.data(), fan, static_cast<double>(plant.fan));
    (void)pack_signal(frame.data.data(), ac, plant.ac_on ? 1.0 : 0.0);
    return frame;
}

CanFrame encode_tpms(const PlantState& plant) noexcept {
    CanFrame frame{};
    frame.id = 0x3B0;
    frame.dlc = 8;
    const SignalSpec temp{0, 8, true, false, 1.0, -40.0};
    for (int i = 0; i < kWheelCount; ++i) {
        const SignalSpec pressure{i * 8, 8, true, false, 2.0, 0.0};
        (void)pack_signal(frame.data.data(), pressure, plant.tire_kpa[i]);
        SignalSpec wheel_temp = temp;
        wheel_temp.start_bit = 32 + i * 8;
        (void)pack_signal(frame.data.data(), wheel_temp, plant.tire_temp_c[i]);
    }
    return frame;
}

CanFrame encode_body(const PlantState& plant) noexcept {
    CanFrame frame{};
    frame.id = 0x400;
    frame.dlc = 8;
    for (int i = 0; i < kWheelCount; ++i) {
        const SignalSpec door{i, 1, true, false, 1.0, 0.0};
        (void)pack_signal(frame.data.data(), door, plant.door_open[i] ? 1.0 : 0.0);
    }
    const SignalSpec belt{4, 1, true, false, 1.0, 0.0};
    const SignalSpec park{5, 1, true, false, 1.0, 0.0};
    (void)pack_signal(frame.data.data(), belt, plant.driver_belt_on ? 1.0 : 0.0);
    (void)pack_signal(frame.data.data(), park, plant.park_brake ? 1.0 : 0.0);
    return frame;
}

void apply_crc_fault(CanFrame& frame) noexcept { corrupt_crc(frame); }

}  // namespace drivecore
