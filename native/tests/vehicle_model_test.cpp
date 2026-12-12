#include "drivecore/engine.h"

#include <gtest/gtest.h>

#include <cmath>
#include <cstdint>
#include <cstring>

namespace {

TEST(VehicleModel, SameSeedAndScenarioAreBitIdentical) {
    auto left = drivecore::Engine::create(99);
    auto right = drivecore::Engine::create(99);
    drivecore::ScenarioRow rows[3]{};
    rows[0] = {0.f, 0.f, 0.f, 20.f, static_cast<std::int32_t>(drivecore::Gear::Park), 0};
    rows[1] = {2.f, 50.f, 0.f, 20.f, static_cast<std::int32_t>(drivecore::Gear::Drive), 0};
    rows[2] = {12.f, 50.f, 1.f, 18.f, static_cast<std::int32_t>(drivecore::Gear::Drive), 0};
    ASSERT_EQ(left->load_scenario(rows, 3), 0);
    ASSERT_EQ(right->load_scenario(rows, 3), 0);
    left->advance_for_test(4000);
    right->advance_for_test(4000);
    drivecore::VehicleSnapshotWire a{};
    drivecore::VehicleSnapshotWire b{};
    left->read_snapshot(a);
    right->read_snapshot(b);
    EXPECT_EQ(std::memcmp(&a, &b, sizeof(a)), 0);
}

TEST(VehicleModel, TracksTargetSpeedAndDischargesBattery) {
    auto engine = drivecore::Engine::create(1);
    drivecore::ScenarioRow rows[2]{};
    rows[0] = {0.f, 0.f, 0.f, 20.f, static_cast<std::int32_t>(drivecore::Gear::Drive), 0};
    rows[1] = {1.f, 60.f, 0.f, 20.f, static_cast<std::int32_t>(drivecore::Gear::Drive), 0};
    ASSERT_EQ(engine->load_scenario(rows, 2), 0);
    drivecore::VehicleSnapshotWire before{};
    engine->advance_for_test(50);
    engine->read_snapshot(before);
    engine->advance_for_test(8000);
    drivecore::VehicleSnapshotWire after{};
    engine->read_snapshot(after);
    EXPECT_NEAR(after.speed_mps, 60.f / 3.6f, 1.5f);
    EXPECT_LT(after.soc_percent, before.soc_percent);
    EXPECT_GT(after.motor_rpm, 100.f);
}

}  // namespace
