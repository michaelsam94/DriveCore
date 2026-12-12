#pragma once

#include "drivecore/wire.h"

#include <cstdint>
#include <memory>

namespace drivecore {

class Engine {
   public:
    static std::unique_ptr<Engine> create(std::uint64_t seed);
    ~Engine();
    Engine(const Engine&) = delete;
    Engine& operator=(const Engine&) = delete;

    void start();
    void stop();
    [[nodiscard]] int load_scenario(const ScenarioRow* rows, int count);
    void set_external_inputs(float speed_mps, int gear);
    void clear_external_inputs();
    void set_run_mode(int mode);
    void set_alert_policy(const AlertPolicyWire& policy);
    void set_climate(float setpoint_c, int fan, int ac_on);
    void inject_fault(int type, float param);
    void set_monitor_attached(bool attached);
    std::uint64_t read_snapshot(VehicleSnapshotWire& out);
    int drain_frames(CanRecord* dst, int max);
    int drain_alerts(AlertEventWire* dst, int max);
    int drain_logs(char* dst, int dst_bytes, int max_records);
    void read_stats(std::int64_t* dst, int n);
    void advance_for_test(int ticks);

   private:
    struct Impl;
    explicit Engine(std::uint64_t seed);
    std::unique_ptr<Impl> impl_;
};

}  // namespace drivecore
