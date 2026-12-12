#include "alert_engine.h"

#include <gtest/gtest.h>

#include <cstring>

namespace {

drivecore::AlertSample base_sample() {
    drivecore::AlertSample sample{};
    sample.speed_mps = 10.f;
    sample.soc_percent = 80.f;
    sample.pack_temp_c = 30.f;
    sample.belt_on = true;
    for (int i = 0; i < drivecore::kWheelCount; ++i) {
        sample.tire_kpa[i] = 240.f;
    }
    return sample;
}

int count_type(const drivecore::AlertEventWire* events, int n, drivecore::AlertType type, drivecore::AlertPhase phase) {
    int count = 0;
    for (int i = 0; i < n; ++i) {
        if (events[i].type == static_cast<std::uint32_t>(type) && events[i].phase == static_cast<std::uint8_t>(phase)) {
            ++count;
        }
    }
    return count;
}

TEST(AlertEngine, OverspeedDebounceAndHysteresis) {
    drivecore::AlertEngine engine;
    auto sample = base_sample();
    sample.speed_mps = (50.f / 3.6f) * 1.06f;
    drivecore::AlertEventWire events[8];
    int raises = 0;
    for (int ms = 0; ms < 1999; ++ms) {
        const int n = engine.evaluate(sample, static_cast<std::uint64_t>(ms), events, 8);
        raises += count_type(events, n, drivecore::AlertType::Overspeed, drivecore::AlertPhase::Raised);
    }
    EXPECT_EQ(raises, 0);
    const int n = engine.evaluate(sample, 1999, events, 8);
    EXPECT_EQ(count_type(events, n, drivecore::AlertType::Overspeed, drivecore::AlertPhase::Raised), 1);

    sample.speed_mps = 40.f / 3.6f;
    int clears = 0;
    for (int ms = 0; ms < 3000; ++ms) {
        const int produced = engine.evaluate(sample, static_cast<std::uint64_t>(2000 + ms), events, 8);
        clears += count_type(events, produced, drivecore::AlertType::Overspeed, drivecore::AlertPhase::Cleared);
    }
    EXPECT_EQ(clears, 1);
}

TEST(AlertEngine, TireCriticalOnRapidLossAndLowThreshold) {
    drivecore::AlertEngine engine;
    auto sample = base_sample();
    drivecore::AlertEventWire events[8];
    sample.tire_kpa[0] = 130.f;
    const int n = engine.evaluate(sample, 0, events, 8);
    EXPECT_EQ(count_type(events, n, drivecore::AlertType::TireCritical, drivecore::AlertPhase::Raised), 1);

    drivecore::AlertEngine rate_engine;
    sample = base_sample();
    bool saw = false;
    for (int sec = 0; sec < 4; ++sec) {
        sample.tire_kpa[1] = 240.f - static_cast<float>(sec) * 30.f;
        for (int ms = 0; ms < 1000; ++ms) {
            const int produced = rate_engine.evaluate(sample, static_cast<std::uint64_t>(sec * 1000 + ms), events, 8);
            if (count_type(events, produced, drivecore::AlertType::TireCritical, drivecore::AlertPhase::Raised) > 0) {
                saw = true;
            }
        }
    }
    EXPECT_TRUE(saw);
}

TEST(AlertEngine, HarshBrakeIsASingleShot) {
    drivecore::AlertEngine engine;
    auto sample = base_sample();
    sample.long_accel_mps2 = -5.f;
    drivecore::AlertEventWire events[4];
    int raises = 0;
    for (int ms = 0; ms < 500; ++ms) {
        const int n = engine.evaluate(sample, static_cast<std::uint64_t>(ms), events, 4);
        raises += count_type(events, n, drivecore::AlertType::HarshBrake, drivecore::AlertPhase::Raised);
    }
    EXPECT_EQ(raises, 1);
}

TEST(AlertEngine, DoorOpenWhileMovingIsCritical) {
    drivecore::AlertEngine engine;
    auto sample = base_sample();
    sample.speed_mps = 6.f / 3.6f;
    sample.door_open[0] = true;
    drivecore::AlertEventWire events[4];
    const int n = engine.evaluate(sample, 0, events, 4);
    EXPECT_EQ(count_type(events, n, drivecore::AlertType::DoorOpenMoving, drivecore::AlertPhase::Raised), 1);
    EXPECT_EQ(events[0].severity, static_cast<std::uint8_t>(drivecore::Severity::Critical));
}

TEST(AlertEngine, SocCriticalPreemptsWarning) {
    drivecore::AlertEngine engine;
    auto sample = base_sample();
    sample.soc_percent = 4.f;
    drivecore::AlertEventWire events[8];
    const int n = engine.evaluate(sample, 0, events, 8);
    EXPECT_EQ(count_type(events, n, drivecore::AlertType::SocCritical, drivecore::AlertPhase::Raised), 1);
    EXPECT_EQ(count_type(events, n, drivecore::AlertType::SocLow, drivecore::AlertPhase::Raised), 0);
}

}  // namespace
