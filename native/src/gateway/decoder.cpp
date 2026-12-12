#include "decoder.h"

#include "dbc_codec.h"

namespace drivecore {
namespace {

constexpr SignalSpec kSpeed{0, 16, true, false, 0.01, 0.0};
constexpr SignalSpec kRpm{16, 16, true, true, 1.0, 0.0};
constexpr SignalSpec kGear{32, 4, true, false, 1.0, 0.0};
constexpr SignalSpec kLong{0, 16, true, true, 0.01, 0.0};
constexpr SignalSpec kLat{16, 16, true, true, 0.01, 0.0};
constexpr SignalSpec kSoc{0, 10, true, false, 0.1, 0.0};
constexpr SignalSpec kVolts{10, 16, true, false, 0.1, 0.0};
constexpr SignalSpec kAmps{26, 16, true, true, 0.1, 0.0};
constexpr SignalSpec kPackTemp{42, 8, true, false, 1.0, -40.0};
constexpr SignalSpec kCabin{0, 8, true, false, 0.5, -40.0};
constexpr SignalSpec kSetpoint{8, 8, true, false, 0.5, -40.0};
constexpr SignalSpec kFan{16, 4, true, false, 1.0, 0.0};
constexpr SignalSpec kAc{20, 1, true, false, 1.0, 0.0};
constexpr SignalSpec kBelt{4, 1, true, false, 1.0, 0.0};
constexpr SignalSpec kPark{5, 1, true, false, 1.0, 0.0};

}  // namespace

void GatewayDecoder::reset() noexcept {
    store_.reset();
    vcu_e2e_ = {};
    imu_e2e_ = {};
}

void GatewayDecoder::refresh(std::uint64_t time_ms, const AlertPolicyWire& policy) noexcept {
    store_.refresh_staleness(time_ms, policy.signal_lost_factor, policy.signal_lost_clear_ms);
}

void GatewayDecoder::on_frame(const CanFrame& frame, std::uint64_t time_ms, const AlertPolicyWire& policy) noexcept {
    const std::uint8_t* data = frame.data.data();
    switch (frame.id) {
        case 0x0C1: {
            store_.mark_ecu(0, time_ms);
            const bool ok = e2e_check(data, vcu_e2e_, static_cast<int>(policy.e2e_fail_streak),
                                      static_cast<int>(policy.e2e_recover_frames));
            if (!ok) {
                return;
            }
            store_.set_speed(static_cast<float>(unpack_signal(data, kSpeed) / 3.6), time_ms);
            store_.set_powertrain(static_cast<float>(unpack_signal(data, kRpm)), static_cast<int>(unpack_signal(data, kGear)),
                                  time_ms);
            break;
        }
        case 0x110: {
            store_.mark_ecu(1, time_ms);
            const bool ok = e2e_check(data, imu_e2e_, static_cast<int>(policy.e2e_fail_streak),
                                      static_cast<int>(policy.e2e_recover_frames));
            if (!ok) {
                return;
            }
            store_.set_imu(static_cast<float>(unpack_signal(data, kLong)), static_cast<float>(unpack_signal(data, kLat)),
                           time_ms);
            break;
        }
        case 0x1A0: {
            store_.mark_ecu(2, time_ms);
            store_.set_battery(static_cast<float>(unpack_signal(data, kSoc)), static_cast<float>(unpack_signal(data, kVolts)),
                               static_cast<float>(unpack_signal(data, kAmps)), static_cast<float>(unpack_signal(data, kPackTemp)),
                               time_ms);
            break;
        }
        case 0x2F0: {
            store_.mark_ecu(3, time_ms);
            store_.set_climate(static_cast<float>(unpack_signal(data, kCabin)), static_cast<float>(unpack_signal(data, kSetpoint)),
                               static_cast<int>(unpack_signal(data, kFan)), unpack_signal(data, kAc) > 0.5, time_ms);
            break;
        }
        case 0x3B0: {
            store_.mark_ecu(4, time_ms);
            float kpa[4];
            float temps[4];
            for (int i = 0; i < kWheelCount; ++i) {
                const SignalSpec pressure{i * 8, 8, true, false, 2.0, 0.0};
                const SignalSpec temp{32 + i * 8, 8, true, false, 1.0, -40.0};
                kpa[i] = static_cast<float>(unpack_signal(data, pressure));
                temps[i] = static_cast<float>(unpack_signal(data, temp));
            }
            store_.set_tires(kpa, temps, time_ms);
            break;
        }
        case 0x400: {
            store_.mark_ecu(5, time_ms);
            bool doors[4];
            for (int i = 0; i < kWheelCount; ++i) {
                const SignalSpec door{i, 1, true, false, 1.0, 0.0};
                doors[i] = unpack_signal(data, door) > 0.5;
            }
            store_.set_body(doors, unpack_signal(data, kBelt) > 0.5, unpack_signal(data, kPark) > 0.5, time_ms);
            break;
        }
        default:
            break;
    }
}

}  // namespace drivecore
