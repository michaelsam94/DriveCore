#include "dbc_codec.h"

#include <gtest/gtest.h>

#include <cmath>
#include <cstdint>
#include <random>

namespace {

drivecore::SignalSpec spec(int start, int length, bool intel, bool is_signed, double factor, double offset) {
    return drivecore::SignalSpec{start, length, intel, is_signed, factor, offset};
}

void round_trip(const drivecore::SignalSpec& signal, double physical) {
    std::uint8_t data[8]{};
    ASSERT_TRUE(drivecore::pack_signal(data, signal, physical));
    const double decoded = drivecore::unpack_signal(data, signal);
    EXPECT_NEAR(decoded, physical, std::fabs(signal.factor) / 2.0 + 1e-6);
}

TEST(DbcCodec, IntelRoundTrip) {
    std::mt19937 rng(42);
    std::uniform_real_distribution<double> speed(0.0, 300.0);
    std::uniform_real_distribution<double> signed_rpm(-8000.0, 8000.0);
    const auto speed_spec = spec(0, 16, true, false, 0.01, 0.0);
    const auto rpm_spec = spec(16, 16, true, true, 1.0, 0.0);
    const auto temp_spec = spec(42, 8, true, false, 1.0, -40.0);
    for (int i = 0; i < 200; ++i) {
        round_trip(speed_spec, speed(rng));
        round_trip(rpm_spec, signed_rpm(rng));
        round_trip(temp_spec, 20.0 + static_cast<double>(i % 40));
    }
}

TEST(DbcCodec, MotorolaRoundTrip) {
    std::mt19937 rng(7);
    std::uniform_real_distribution<double> values(-100.0, 100.0);
    const auto moto = spec(7, 16, false, true, 0.01, 0.0);
    for (int i = 0; i < 100; ++i) {
        round_trip(moto, values(rng));
    }
    std::uint8_t data[8]{};
    ASSERT_TRUE(drivecore::pack_signal(data, spec(7, 8, false, false, 1.0, 0.0), 0xA5));
    EXPECT_EQ(data[0], 0xA5);
}

TEST(DbcCodec, RejectsSignalsThatDoNotFit) {
    std::uint8_t data[8]{};
    EXPECT_FALSE(drivecore::pack_signal(data, spec(60, 8, true, false, 1.0, 0.0), 1.0));
}

}  // namespace
