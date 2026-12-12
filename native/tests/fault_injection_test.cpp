#include "drivecore/engine.h"

#include <gtest/gtest.h>

namespace {

bool saw(const drivecore::AlertEventWire* events, int n, drivecore::AlertType type) {
    for (int i = 0; i < n; ++i) {
        if (events[i].type == static_cast<std::uint32_t>(type) &&
            events[i].phase == static_cast<std::uint8_t>(drivecore::AlertPhase::Raised)) {
            return true;
        }
    }
    return false;
}

TEST(FaultInjection, SilentTpmsRaisesSignalLostAfterThreePeriods) {
    auto engine = drivecore::Engine::create(3);
    engine->inject_fault(static_cast<int>(drivecore::FaultType::EcuSilent), 4.f);
    engine->advance_for_test(3500);
    drivecore::AlertEventWire events[64];
    bool found = false;
    for (int i = 0; i < 20; ++i) {
        const int n = engine->drain_alerts(events, 64);
        for (int j = 0; j < n; ++j) {
            if (events[j].type == static_cast<std::uint32_t>(drivecore::AlertType::SignalLost) && events[j].aux == 4 &&
                events[j].phase == static_cast<std::uint8_t>(drivecore::AlertPhase::Raised)) {
                found = true;
            }
        }
    }
    EXPECT_TRUE(found);
    drivecore::VehicleSnapshotWire snap{};
    engine->read_snapshot(snap);
    EXPECT_EQ(snap.quality[static_cast<int>(drivecore::SignalSlot::Tires)], static_cast<std::uint8_t>(drivecore::Quality::Invalid));
}

TEST(FaultInjection, CrcCorruptionRaisesE2e) {
    auto engine = drivecore::Engine::create(4);
    engine->inject_fault(static_cast<int>(drivecore::FaultType::CrcCorrupt), 1.f);
    engine->advance_for_test(80);
    drivecore::AlertEventWire events[32];
    bool found = false;
    const int n = engine->drain_alerts(events, 32);
    found = saw(events, n, drivecore::AlertType::E2eFailure);
    EXPECT_TRUE(found);
}

}  // namespace
