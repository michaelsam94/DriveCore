#include "spsc_ring.h"

#include <gtest/gtest.h>

#include <atomic>
#include <cstdint>
#include <thread>
#include <vector>

namespace {

TEST(SpscRing, PreservesOrderUnderLoad) {
    drivecore::SpscRing<std::uint64_t, 1024> ring;
    constexpr int kCount = 10000000;
    std::atomic<bool> failed{false};
    std::thread producer([&] {
        for (int i = 0; i < kCount; ++i) {
            while (!ring.try_push(static_cast<std::uint64_t>(i))) {
            }
        }
    });
    std::uint64_t expect = 0;
    int got = 0;
    while (got < kCount) {
        std::uint64_t value = 0;
        if (ring.try_pop(value)) {
            if (value != expect) {
                failed.store(true);
                break;
            }
            ++expect;
            ++got;
        }
    }
    producer.join();
    EXPECT_FALSE(failed.load());
    EXPECT_EQ(got, kCount);
}

TEST(SpscRing, DropNewestWhenFull) {
    drivecore::SpscRing<int, 8> ring;
    int dropped = 0;
    for (int i = 0; i < 20; ++i) {
        if (!ring.try_push(i)) {
            ++dropped;
        }
    }
    EXPECT_EQ(dropped, 12);
    int value = -1;
    ASSERT_TRUE(ring.try_pop(value));
    EXPECT_EQ(value, 0);
}

}  // namespace
