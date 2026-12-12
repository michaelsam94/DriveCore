#include "e2e.h"

#include <gtest/gtest.h>

#include <cstring>

namespace {

TEST(E2e, SaeJ1850KnownAnswer) {
    const auto* text = reinterpret_cast<const std::uint8_t*>("123456789");
    EXPECT_EQ(drivecore::crc8_sae_j1850(text, 9), 0x4B);
    const std::uint8_t bytes[] = {0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77};
    EXPECT_EQ(drivecore::crc8_sae_j1850(bytes, 7), 0xD0);
}

TEST(E2e, CounterAndCrcRoundTrip) {
    drivecore::E2eProtector protector;
    drivecore::E2eChecker checker;
    std::uint8_t previous = 0xFF;
    for (int i = 0; i < 20; ++i) {
        std::uint8_t data[8]{};
        data[0] = static_cast<std::uint8_t>(i);
        drivecore::e2e_seal(data, protector);
        EXPECT_TRUE(drivecore::e2e_check(data, checker, 3, 10));
        EXPECT_NE(data[6] & 0x0F, previous);
        previous = static_cast<std::uint8_t>(data[6] & 0x0F);
    }
    EXPECT_FALSE(checker.failed);
}

TEST(E2e, ThreeConsecutiveFailuresLatchAndTenGoodFramesClear) {
    drivecore::E2eChecker checker;
    std::uint8_t data[8]{};
    data[7] = 0x00;
    EXPECT_FALSE(drivecore::e2e_check(data, checker, 3, 10));
    EXPECT_FALSE(drivecore::e2e_check(data, checker, 3, 10));
    EXPECT_FALSE(checker.failed);
    EXPECT_FALSE(drivecore::e2e_check(data, checker, 3, 10));
    EXPECT_TRUE(checker.failed);

    drivecore::E2eProtector protector;
    protector.counter = 1;
    for (int i = 0; i < 9; ++i) {
        std::uint8_t good[8]{};
        drivecore::e2e_seal(good, protector);
        EXPECT_TRUE(drivecore::e2e_check(good, checker, 3, 10));
        EXPECT_TRUE(checker.failed);
    }
    std::uint8_t good[8]{};
    drivecore::e2e_seal(good, protector);
    EXPECT_TRUE(drivecore::e2e_check(good, checker, 3, 10));
    EXPECT_FALSE(checker.failed);
}

}  // namespace
