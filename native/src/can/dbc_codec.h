#pragma once

#include <cstddef>
#include <cstdint>

namespace drivecore {

struct SignalSpec {
    int start_bit;
    int length;
    bool intel;
    bool is_signed;
    double factor;
    double offset;
};

// Returns false when the signal does not fit in an 8-byte frame.
[[nodiscard]] bool pack_signal(std::uint8_t data[8], const SignalSpec& spec, double physical) noexcept;

[[nodiscard]] double unpack_signal(const std::uint8_t data[8], const SignalSpec& spec) noexcept;

}  // namespace drivecore
