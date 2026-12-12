#include "drivecore/wire.h"

#include <gtest/gtest.h>

namespace {

TEST(WireLayout, PackedSizesAndOffsets) {
    drivecore::WireLayout layout{};
    drivecore::fill_wire_layout(layout);
    EXPECT_EQ(layout.can_bytes, 24);
    EXPECT_EQ(layout.snapshot_bytes, 136);
    EXPECT_EQ(layout.alert_bytes, 32);
    EXPECT_EQ(layout.policy_bytes, 104);
    EXPECT_EQ(layout.scenario_row_bytes, 24);
    EXPECT_EQ(layout.can_off_timestamp, 0);
    EXPECT_EQ(layout.can_off_id, 8);
    EXPECT_EQ(layout.can_off_dlc, 12);
    EXPECT_EQ(layout.can_off_flags, 13);
    EXPECT_EQ(layout.can_off_data, 16);
    EXPECT_EQ(layout.snap_off_sequence, 0);
    EXPECT_EQ(layout.snap_off_speed, 16);
    EXPECT_EQ(layout.snap_off_gear, 24);
    EXPECT_EQ(layout.snap_off_soc, 28);
    EXPECT_EQ(layout.alert_off_type, 8);
    EXPECT_EQ(layout.alert_off_severity, 12);
    EXPECT_EQ(layout.alert_off_value, 16);
}

}  // namespace
