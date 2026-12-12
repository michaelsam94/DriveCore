#pragma once

#include "can_frame.h"
#include "e2e.h"
#include "vehicle_model.h"

namespace drivecore {

enum class EcuId : int { Vcu = 0, Imu = 1, Bms = 2, Hvac = 3, Tpms = 4, Body = 5 };

struct EcuTiming {
    int period_ms;
    int phase_ms;
};

[[nodiscard]] constexpr EcuTiming ecu_timing(EcuId id) noexcept {
    switch (id) {
        case EcuId::Vcu:
            return {10, 0};
        case EcuId::Imu:
            return {10, 1};
        case EcuId::Bms:
            return {100, 2};
        case EcuId::Hvac:
            return {500, 3};
        case EcuId::Tpms:
            return {1000, 4};
        case EcuId::Body:
            return {200, 5};
    }
    return {1000, 0};
}

[[nodiscard]] CanFrame encode_vcu(const PlantState& plant, E2eProtector& e2e) noexcept;
[[nodiscard]] CanFrame encode_imu(const PlantState& plant, E2eProtector& e2e) noexcept;
[[nodiscard]] CanFrame encode_bms(const PlantState& plant) noexcept;
[[nodiscard]] CanFrame encode_hvac(const PlantState& plant) noexcept;
[[nodiscard]] CanFrame encode_tpms(const PlantState& plant) noexcept;
[[nodiscard]] CanFrame encode_body(const PlantState& plant) noexcept;
void apply_crc_fault(CanFrame& frame) noexcept;

}  // namespace drivecore
