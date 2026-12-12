#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <type_traits>

namespace drivecore {

inline constexpr int kEcuCount = 6;
inline constexpr int kWheelCount = 4;
inline constexpr int kQualityCount = 16;
inline constexpr int kStatsCount = 16;
inline constexpr int kMaxScenarioRows = 4096;
inline constexpr int kLogTextBytes = 96;

enum class Quality : std::uint8_t { Good = 0, Stale = 1, Invalid = 2, Unsupported = 3 };

enum class Gear : std::int32_t { Park = 0, Reverse = 1, Neutral = 2, Drive = 3 };

enum class FuelProfile : std::uint8_t { Bev = 0, Ice = 1 };

enum class AlertType : std::uint32_t {
    Overspeed = 1,
    TireLow = 2,
    TireCritical = 3,
    SocLow = 4,
    SocCritical = 5,
    BatteryWarn = 6,
    BatteryCritical = 7,
    HarshBrake = 8,
    DoorOpenMoving = 9,
    Seatbelt = 10,
    SignalLost = 11,
    E2eFailure = 12,
};

enum class Severity : std::uint8_t { Info = 0, Warning = 1, Critical = 2 };

enum class AlertPhase : std::uint8_t { Raised = 0, Cleared = 1 };

enum class RunMode : int { Standalone = 0, VhalDriven = 1, VhalOnly = 2 };

enum class FaultType : int {
    Clear = 0,
    EcuSilent = 1,
    BusOff = 2,
    CrcCorrupt = 3,
    StuckSignal = 4,
    FrameDrop = 5,
};

enum class SignalSlot : int {
    Speed = 0,
    Gear = 1,
    Soc = 2,
    Range = 3,
    Power = 4,
    Rpm = 5,
    LongAccel = 6,
    LatAccel = 7,
    PackVoltage = 8,
    PackCurrent = 9,
    PackTemp = 10,
    Cabin = 11,
    Setpoint = 12,
    Outside = 13,
    Tires = 14,
    Body = 15,
};

enum class StatSlot : int {
    TickP50Us = 0,
    TickP99Us = 1,
    TickMaxUs = 2,
    DroppedFrames = 3,
    FrameRingFillPermille = 4,
    AlertRingFillPermille = 5,
    ProducedFrames = 6,
    SnapshotSequence = 7,
    NativeHeapBytes = 8,
    TickCount = 9,
    BusLoadPermille = 10,
    FramesPerSec = 11,
    AlertOverflows = 12,
    DeadlineResyncs = 13,
    MonitorAttached = 14,
    RunMode = 15,
};

// CanRecord: 24 bytes, native little-endian. See docs/NATIVE.md.
struct CanRecord {
    std::uint64_t timestamp_ns;
    std::uint32_t id;
    std::uint8_t dlc;
    std::uint8_t flags;
    std::uint16_t reserved;
    std::array<std::uint8_t, 8> data;
};
static_assert(std::is_trivially_copyable_v<CanRecord>);
static_assert(sizeof(CanRecord) == 24);
static_assert(offsetof(CanRecord, timestamp_ns) == 0);
static_assert(offsetof(CanRecord, id) == 8);
static_assert(offsetof(CanRecord, dlc) == 12);
static_assert(offsetof(CanRecord, flags) == 13);
static_assert(offsetof(CanRecord, data) == 16);

inline constexpr std::uint8_t kFlagExtended = 0x01;
inline constexpr std::uint8_t kFlagError = 0x02;
inline constexpr std::uint8_t kFlagE2eFail = 0x04;

struct AlertEventWire {
    std::uint64_t timestamp_ns;
    std::uint32_t type;
    std::uint8_t severity;
    std::uint8_t phase;
    std::uint16_t aux;
    float value;
    float threshold;
    std::uint32_t reserved;
    std::uint32_t pad;
};
static_assert(std::is_trivially_copyable_v<AlertEventWire>);
static_assert(sizeof(AlertEventWire) == 32);
static_assert(offsetof(AlertEventWire, type) == 8);
static_assert(offsetof(AlertEventWire, severity) == 12);
static_assert(offsetof(AlertEventWire, value) == 16);

struct VehicleSnapshotWire {
    std::uint64_t sequence;
    std::uint64_t timestamp_ns;
    float speed_mps;
    float speed_limit_mps;
    std::int32_t gear;
    float soc_percent;
    float range_m;
    float power_kw;
    float motor_rpm;
    float long_accel_mps2;
    float lat_accel_mps2;
    float pack_voltage_v;
    float pack_current_a;
    float pack_temp_c;
    float cabin_temp_c;
    float setpoint_c;
    float outside_temp_c;
    std::uint8_t fan_level;
    std::uint8_t ac_on;
    std::uint8_t driver_belt_on;
    std::uint8_t park_brake_on;
    std::uint8_t door_open[4];
    float tire_pressure_kpa[4];
    float tire_temp_c[4];
    std::uint8_t quality[kQualityCount];
    std::uint8_t fuel_type;
    std::uint8_t night_mode;
    std::uint8_t pad[2];
};
static_assert(std::is_trivially_copyable_v<VehicleSnapshotWire>);
static_assert(sizeof(VehicleSnapshotWire) == 136);
static_assert(offsetof(VehicleSnapshotWire, sequence) == 0);
static_assert(offsetof(VehicleSnapshotWire, speed_mps) == 16);
static_assert(offsetof(VehicleSnapshotWire, gear) == 24);
static_assert(offsetof(VehicleSnapshotWire, soc_percent) == 28);

struct ScenarioRow {
    float t_s;
    float speed_kmh;
    float grade_pct;
    float ambient_c;
    std::int32_t gear;
    std::uint32_t events;
};
static_assert(std::is_trivially_copyable_v<ScenarioRow>);
static_assert(sizeof(ScenarioRow) == 24);

inline constexpr std::uint32_t kEventTireLeak = 1u << 0;
inline constexpr std::uint32_t kEventThermal = 1u << 1;
inline constexpr std::uint32_t kEventDoorAjar = 1u << 2;
inline constexpr std::uint32_t kEventBeltOff = 1u << 3;

struct AlertPolicyWire {
    float overspeed_factor;
    float speed_limit_mps;
    float tire_low_kpa;
    float tire_low_clear_kpa;
    float tire_critical_kpa;
    float tire_critical_clear_kpa;
    float tire_rapid_kpa_per_min;
    float soc_warn_percent;
    float soc_warn_clear_percent;
    float soc_crit_percent;
    float soc_crit_clear_percent;
    float batt_warn_c;
    float batt_warn_clear_c;
    float batt_crit_c;
    float batt_crit_clear_c;
    float harsh_brake_mps2;
    float door_raise_mps;
    float door_clear_mps;
    float belt_raise_mps;
    std::uint32_t overspeed_raise_ms;
    std::uint32_t overspeed_clear_ms;
    std::uint32_t harsh_brake_ms;
    std::uint32_t e2e_fail_streak;
    std::uint32_t e2e_recover_frames;
    std::uint32_t signal_lost_factor;
    std::uint32_t signal_lost_clear_ms;
};
static_assert(std::is_trivially_copyable_v<AlertPolicyWire>);
static_assert(sizeof(AlertPolicyWire) == 104);

struct ClimateCommand {
    float setpoint_c;
    std::uint8_t fan;
    std::uint8_t ac_on;
    std::uint8_t valid;
    std::uint8_t pad;
};
static_assert(std::is_trivially_copyable_v<ClimateCommand>);

struct ExternalInput {
    float speed_mps;
    std::int32_t gear;
    std::uint8_t valid;
    std::uint8_t pad[3];
};
static_assert(std::is_trivially_copyable_v<ExternalInput>);

struct LogRecord {
    std::array<char, kLogTextBytes> text;
};
static_assert(std::is_trivially_copyable_v<LogRecord>);

struct WireLayout {
    std::int32_t snapshot_bytes;
    std::int32_t can_bytes;
    std::int32_t alert_bytes;
    std::int32_t policy_bytes;
    std::int32_t scenario_row_bytes;
    std::int32_t can_off_timestamp;
    std::int32_t can_off_id;
    std::int32_t can_off_dlc;
    std::int32_t can_off_flags;
    std::int32_t can_off_data;
    std::int32_t snap_off_sequence;
    std::int32_t snap_off_speed;
    std::int32_t snap_off_gear;
    std::int32_t snap_off_soc;
    std::int32_t alert_off_type;
    std::int32_t alert_off_severity;
    std::int32_t alert_off_value;
};

inline constexpr int kWireLayoutCount = 17;

[[nodiscard]] inline AlertPolicyWire default_alert_policy() noexcept {
    AlertPolicyWire policy{};
    policy.overspeed_factor = 1.05f;
    policy.speed_limit_mps = 50.f / 3.6f;
    policy.tire_low_kpa = 180.f;
    policy.tire_low_clear_kpa = 190.f;
    policy.tire_critical_kpa = 140.f;
    policy.tire_critical_clear_kpa = 190.f;
    policy.tire_rapid_kpa_per_min = 10.f;
    policy.soc_warn_percent = 15.f;
    policy.soc_warn_clear_percent = 17.f;
    policy.soc_crit_percent = 5.f;
    policy.soc_crit_clear_percent = 7.f;
    policy.batt_warn_c = 55.f;
    policy.batt_warn_clear_c = 52.f;
    policy.batt_crit_c = 60.f;
    policy.batt_crit_clear_c = 57.f;
    policy.harsh_brake_mps2 = 4.f;
    policy.door_raise_mps = 5.f / 3.6f;
    policy.door_clear_mps = 3.f / 3.6f;
    policy.belt_raise_mps = 10.f / 3.6f;
    policy.overspeed_raise_ms = 2000;
    policy.overspeed_clear_ms = 3000;
    policy.harsh_brake_ms = 150;
    policy.e2e_fail_streak = 3;
    policy.e2e_recover_frames = 10;
    policy.signal_lost_factor = 3;
    policy.signal_lost_clear_ms = 1000;
    return policy;
}

inline void fill_wire_layout(WireLayout& out) noexcept {
    out.snapshot_bytes = static_cast<std::int32_t>(sizeof(VehicleSnapshotWire));
    out.can_bytes = static_cast<std::int32_t>(sizeof(CanRecord));
    out.alert_bytes = static_cast<std::int32_t>(sizeof(AlertEventWire));
    out.policy_bytes = static_cast<std::int32_t>(sizeof(AlertPolicyWire));
    out.scenario_row_bytes = static_cast<std::int32_t>(sizeof(ScenarioRow));
    out.can_off_timestamp = static_cast<std::int32_t>(offsetof(CanRecord, timestamp_ns));
    out.can_off_id = static_cast<std::int32_t>(offsetof(CanRecord, id));
    out.can_off_dlc = static_cast<std::int32_t>(offsetof(CanRecord, dlc));
    out.can_off_flags = static_cast<std::int32_t>(offsetof(CanRecord, flags));
    out.can_off_data = static_cast<std::int32_t>(offsetof(CanRecord, data));
    out.snap_off_sequence = static_cast<std::int32_t>(offsetof(VehicleSnapshotWire, sequence));
    out.snap_off_speed = static_cast<std::int32_t>(offsetof(VehicleSnapshotWire, speed_mps));
    out.snap_off_gear = static_cast<std::int32_t>(offsetof(VehicleSnapshotWire, gear));
    out.snap_off_soc = static_cast<std::int32_t>(offsetof(VehicleSnapshotWire, soc_percent));
    out.alert_off_type = static_cast<std::int32_t>(offsetof(AlertEventWire, type));
    out.alert_off_severity = static_cast<std::int32_t>(offsetof(AlertEventWire, severity));
    out.alert_off_value = static_cast<std::int32_t>(offsetof(AlertEventWire, value));
}

}  // namespace drivecore
