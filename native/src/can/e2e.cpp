#include "e2e.h"

namespace drivecore {

std::uint8_t crc8_sae_j1850(const std::uint8_t* data, std::size_t len) noexcept {
    std::uint8_t crc = 0xFF;
    for (std::size_t i = 0; i < len; ++i) {
        crc = static_cast<std::uint8_t>(crc ^ data[i]);
        for (int bit = 0; bit < 8; ++bit) {
            if ((crc & 0x80u) != 0u) {
                crc = static_cast<std::uint8_t>(static_cast<std::uint8_t>(crc << 1) ^ 0x1Du);
            } else {
                crc = static_cast<std::uint8_t>(crc << 1);
            }
        }
    }
    return static_cast<std::uint8_t>(crc ^ 0xFFu);
}

void e2e_seal(std::uint8_t data[8], E2eProtector& protector) noexcept {
    data[6] = static_cast<std::uint8_t>((data[6] & 0xF0u) | (protector.counter & 0x0Fu));
    data[7] = crc8_sae_j1850(data, 7);
    protector.counter = static_cast<std::uint8_t>((protector.counter + 1u) & 0x0Fu);
}

bool e2e_check(const std::uint8_t data[8], E2eChecker& checker, int fail_threshold, int recover_frames) noexcept {
    const std::uint8_t expect = crc8_sae_j1850(data, 7);
    const bool crc_ok = data[7] == expect;
    const std::uint8_t counter = static_cast<std::uint8_t>(data[6] & 0x0Fu);
    const bool counter_ok = !checker.has_last || counter == static_cast<std::uint8_t>((checker.last_counter + 1u) & 0x0Fu);
    const bool ok = crc_ok && counter_ok;
    checker.has_last = true;
    checker.last_counter = counter;
    if (ok) {
        checker.fail_streak = 0;
        checker.ok_streak += 1;
        if (checker.ok_streak >= recover_frames) {
            checker.failed = false;
        }
    } else {
        checker.ok_streak = 0;
        checker.fail_streak += 1;
        if (checker.fail_streak >= fail_threshold) {
            checker.failed = true;
        }
    }
    return ok;
}

}  // namespace drivecore
