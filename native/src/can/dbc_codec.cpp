#include "dbc_codec.h"

#include <algorithm>
#include <cmath>
#include <cstdint>

namespace drivecore {
namespace {

[[nodiscard]] bool bit_in_frame(int bit) noexcept { return bit >= 0 && bit < 64; }

void set_bit(std::uint8_t data[8], int bit, bool on) noexcept {
    const int byte = bit / 8;
    const int offset = bit % 8;
    const auto mask = static_cast<std::uint8_t>(1u << offset);
    if (on) {
        data[byte] = static_cast<std::uint8_t>(data[byte] | mask);
    } else {
        data[byte] = static_cast<std::uint8_t>(data[byte] & static_cast<std::uint8_t>(~mask));
    }
}

[[nodiscard]] bool get_bit(const std::uint8_t data[8], int bit) noexcept {
    const int byte = bit / 8;
    const int offset = bit % 8;
    return (data[byte] & static_cast<std::uint8_t>(1u << offset)) != 0;
}

[[nodiscard]] bool motorola_bits_fit(int start, int length) noexcept {
    int bit = start;
    for (int i = 0; i < length; ++i) {
        if (!bit_in_frame(bit)) {
            return false;
        }
        if ((bit % 8) == 0) {
            bit += 15;
        } else {
            bit -= 1;
        }
    }
    return true;
}

[[nodiscard]] std::uint64_t physical_to_raw(double physical, const SignalSpec& spec) noexcept {
    const double scaled = (physical - spec.offset) / spec.factor;
    long long raw = std::llround(scaled);
    if (spec.is_signed) {
        const int shift = spec.length - 1;
        const long long min_v = -(1LL << shift);
        const long long max_v = (1LL << shift) - 1;
        raw = std::clamp(raw, min_v, max_v);
    } else {
        const unsigned long long max_u = (spec.length >= 64) ? ~0ull : ((1ull << spec.length) - 1ull);
        if (raw < 0) {
            raw = 0;
        }
        if (static_cast<unsigned long long>(raw) > max_u) {
            raw = static_cast<long long>(max_u);
        }
    }
    const unsigned long long mask = (spec.length >= 64) ? ~0ull : ((1ull << spec.length) - 1ull);
    return static_cast<std::uint64_t>(raw) & mask;
}

[[nodiscard]] double raw_to_physical(std::uint64_t bits, const SignalSpec& spec) noexcept {
    long long raw = static_cast<long long>(bits);
    if (spec.is_signed && spec.length < 64) {
        const std::uint64_t sign = 1ull << (spec.length - 1);
        if ((bits & sign) != 0u) {
            raw = static_cast<long long>(bits | ~((1ull << spec.length) - 1ull));
        }
    }
    return (static_cast<double>(raw) * spec.factor) + spec.offset;
}

}  // namespace

bool pack_signal(std::uint8_t data[8], const SignalSpec& spec, double physical) noexcept {
    if (spec.length <= 0 || spec.length > 64 || spec.factor == 0.0) {
        return false;
    }
    if (spec.intel) {
        if (spec.start_bit < 0 || spec.start_bit + spec.length > 64) {
            return false;
        }
    } else if (!motorola_bits_fit(spec.start_bit, spec.length)) {
        return false;
    }

    const std::uint64_t bits = physical_to_raw(physical, spec);
    if (spec.intel) {
        for (int i = 0; i < spec.length; ++i) {
            set_bit(data, spec.start_bit + i, ((bits >> i) & 1ull) != 0u);
        }
        return true;
    }

    int bit = spec.start_bit;
    for (int i = spec.length - 1; i >= 0; --i) {
        set_bit(data, bit, ((bits >> i) & 1ull) != 0u);
        if ((bit % 8) == 0) {
            bit += 15;
        } else {
            bit -= 1;
        }
    }
    return true;
}

double unpack_signal(const std::uint8_t data[8], const SignalSpec& spec) noexcept {
    if (spec.length <= 0 || spec.length > 64) {
        return 0.0;
    }
    std::uint64_t bits = 0;
    if (spec.intel) {
        if (spec.start_bit < 0 || spec.start_bit + spec.length > 64) {
            return 0.0;
        }
        for (int i = 0; i < spec.length; ++i) {
            if (get_bit(data, spec.start_bit + i)) {
                bits |= (1ull << i);
            }
        }
    } else {
        if (!motorola_bits_fit(spec.start_bit, spec.length)) {
            return 0.0;
        }
        int bit = spec.start_bit;
        for (int i = spec.length - 1; i >= 0; --i) {
            if (get_bit(data, bit)) {
                bits |= (1ull << i);
            }
            if ((bit % 8) == 0) {
                bit += 15;
            } else {
                bit -= 1;
            }
        }
    }
    return raw_to_physical(bits, spec);
}

}  // namespace drivecore
