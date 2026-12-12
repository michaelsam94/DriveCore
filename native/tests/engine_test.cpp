#include "drivecore/engine.h"

#include <gtest/gtest.h>

#include <chrono>
#include <thread>

namespace {

TEST(Engine, StopJoinsWithin100Milliseconds) {
    auto engine = drivecore::Engine::create(5);
    engine->start();
    std::this_thread::sleep_for(std::chrono::milliseconds(30));
    const auto start = std::chrono::steady_clock::now();
    engine->stop();
    const auto elapsed = std::chrono::steady_clock::now() - start;
    EXPECT_LT(elapsed, std::chrono::milliseconds(100));
    std::int64_t stats[16]{};
    engine->read_stats(stats, 16);
    EXPECT_GT(stats[static_cast<int>(drivecore::StatSlot::TickCount)], 0);
}

TEST(Engine, MonitorDropAccountingStaysAtZeroInSteadyState) {
    auto engine = drivecore::Engine::create(6);
    engine->set_monitor_attached(true);
    engine->advance_for_test(2000);
    std::int64_t stats[16]{};
    engine->read_stats(stats, 16);
    EXPECT_EQ(stats[static_cast<int>(drivecore::StatSlot::DroppedFrames)], 0);
    drivecore::CanRecord frames[64];
    const int n = engine->drain_frames(frames, 64);
    EXPECT_GT(n, 0);
    EXPECT_EQ(frames[0].dlc, 8);
}

}  // namespace
