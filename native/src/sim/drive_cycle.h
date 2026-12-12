#pragma once

#include "drivecore/wire.h"

namespace drivecore {

struct StepTargets;

class DriveCycle {
   public:
    void load(const ScenarioRow* rows, int count);
    [[nodiscard]] int size() const noexcept { return count_; }
    [[nodiscard]] StepTargets sample(float time_s) const noexcept;

   private:
    ScenarioRow rows_[kMaxScenarioRows]{};
    int count_{0};
};

}  // namespace drivecore
