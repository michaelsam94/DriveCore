#pragma once

#include "can_frame.h"
#include "vehicle_model.h"

#include <random>

namespace drivecore {

struct DeliveredFrame {
    CanFrame frame{};
    int ecu{0};
};

class VirtualBus {
   public:
    void clear() noexcept { count_ = 0; }

    void submit(const CanFrame& frame, int ecu) noexcept;

    // Lowest id first. Applies bus-off and drop-newest-at-source (frame drop fault).
    // Returns the number of frames written to out.
    int arbitrate(const FaultState& faults, std::mt19937_64& rng, DeliveredFrame* out, int max_out) noexcept;

    void end_tick() noexcept;

    [[nodiscard]] int load_permille() const noexcept { return load_permille_; }
    [[nodiscard]] int frames_per_sec() const noexcept { return frames_per_sec_; }

   private:
    static constexpr int kMaxPerTick = 8;
    DeliveredFrame pending_[kMaxPerTick]{};
    int count_{0};
    int bits_this_window_{0};
    int frames_this_window_{0};
    int frames_per_sec_{0};
    int ticks_in_window_{0};
    int load_permille_{0};
};

}  // namespace drivecore
