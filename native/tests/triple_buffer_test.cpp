#include "triple_buffer.h"

#include <gtest/gtest.h>

#include <atomic>
#include <cstdint>
#include <thread>

namespace {

struct Sample {
    std::uint64_t a;
    std::uint64_t b;
    std::uint64_t c;
    std::uint64_t d;
};

TEST(TripleBuffer, ReaderNeverObservesATornRecord) {
    drivecore::TripleBuffer<Sample> buffer;
    constexpr int kIters = 200000;
    std::atomic<bool> start{false};
    std::atomic<int> torn{0};
    std::thread writer([&] {
        while (!start.load(std::memory_order_acquire)) {
        }
        for (int i = 1; i <= kIters; ++i) {
            Sample& slot = buffer.write_slot();
            const auto value = static_cast<std::uint64_t>(i);
            slot.a = value;
            slot.b = value;
            slot.c = value;
            slot.d = value;
            buffer.publish();
        }
    });
    std::thread reader([&] {
        start.store(true, std::memory_order_release);
        std::uint64_t last = 0;
        for (int i = 0; i < kIters; ++i) {
            const Sample& sample = buffer.read_latest();
            if (!(sample.a == sample.b && sample.b == sample.c && sample.c == sample.d)) {
                torn.fetch_add(1);
            }
            if (sample.a < last) {
                torn.fetch_add(1);
            }
            last = sample.a;
        }
    });
    writer.join();
    reader.join();
    EXPECT_EQ(torn.load(), 0);
    const Sample& final_sample = buffer.read_latest();
    EXPECT_EQ(final_sample.a, static_cast<std::uint64_t>(kIters));
}

}  // namespace
