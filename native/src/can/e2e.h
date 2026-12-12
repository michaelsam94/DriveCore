#pragma once

#include <cstddef>
#include <cstdint>

namespace drivecore {

// SAE J1850 CRC-8: poly 0x1D, init 0xFF, xorout 0xFF, non-reflected.
[[nodiscard]] std::uint8_t crc8_sae_j1850(const std::uint8_t* data, std::size_t len) noexcept;

struct E2eProtector {
    std::uint8_t counter{0};
};

struct E2eChecker {
    std::uint8_t last_counter{0};
    bool has_last{false};
    int fail_streak{0};
    int ok_streak{0};
    bool failed{false};
};

// Writes the 4-bit alive counter into bits 48..51 and CRC8 into byte 7.
void e2e_seal(std::uint8_t data[8], E2eProtector& protector) noexcept;

// Updates checker. Returns true when this frame passed CRC and counter checks.
bool e2e_check(const std::uint8_t data[8], E2eChecker& checker, int fail_threshold, int recover_frames) noexcept;

}  // namespace drivecore
