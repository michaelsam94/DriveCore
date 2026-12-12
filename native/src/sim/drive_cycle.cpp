#include "drive_cycle.h"

#include "vehicle_model.h"

#include <algorithm>

namespace drivecore {

void DriveCycle::load(const ScenarioRow* rows, int count) {
    count_ = std::clamp(count, 0, kMaxScenarioRows);
    for (int i = 0; i < count_; ++i) {
        rows_[i] = rows[i];
    }
}

StepTargets DriveCycle::sample(float time_s) const noexcept {
    StepTargets out{};
    if (count_ <= 0) {
        out.ambient_c = 20.f;
        out.gear = static_cast<int>(Gear::Park);
        return out;
    }
    if (time_s <= rows_[0].t_s || count_ == 1) {
        out.speed_mps = rows_[0].speed_kmh / 3.6f;
        out.gear = rows_[0].gear;
        out.grade_pct = rows_[0].grade_pct;
        out.ambient_c = rows_[0].ambient_c;
        out.events = rows_[0].events;
        return out;
    }
    const ScenarioRow& last = rows_[count_ - 1];
    if (time_s >= last.t_s) {
        out.speed_mps = last.speed_kmh / 3.6f;
        out.gear = last.gear;
        out.grade_pct = last.grade_pct;
        out.ambient_c = last.ambient_c;
        out.events = last.events;
        return out;
    }
    int hi = 1;
    while (hi < count_ && rows_[hi].t_s < time_s) {
        ++hi;
    }
    const ScenarioRow& a = rows_[hi - 1];
    const ScenarioRow& b = rows_[hi];
    const float span = std::max(b.t_s - a.t_s, 1.0e-3f);
    const float u = std::clamp((time_s - a.t_s) / span, 0.f, 1.f);
    out.speed_mps = (a.speed_kmh + (b.speed_kmh - a.speed_kmh) * u) / 3.6f;
    out.gear = a.gear;
    out.grade_pct = a.grade_pct;
    out.ambient_c = a.ambient_c;
    out.events = a.events;
    return out;
}

}  // namespace drivecore
