#include "virtual_bus.h"

#include <algorithm>

namespace drivecore {

void VirtualBus::submit(const CanFrame& frame, int ecu) noexcept {
    if (count_ >= kMaxPerTick) {
        return;
    }
    pending_[count_].frame = frame;
    pending_[count_].ecu = ecu;
    ++count_;
}

int VirtualBus::arbitrate(const FaultState& faults, std::mt19937_64& rng, DeliveredFrame* out, int max_out) noexcept {
    if (faults.bus_off || max_out <= 0) {
        count_ = 0;
        return 0;
    }
    std::sort(pending_, pending_ + count_,
              [](const DeliveredFrame& a, const DeliveredFrame& b) { return a.frame.id < b.frame.id; });
    int written = 0;
    for (int i = 0; i < count_ && written < max_out; ++i) {
        if (faults.drop_probability > 0.f) {
            const std::uint64_t draw = rng();
            const double unit = static_cast<double>(draw >> 11) / static_cast<double>(1ull << 53);
            if (unit < static_cast<double>(faults.drop_probability)) {
                continue;
            }
        }
        out[written] = pending_[i];
        const int bits = 47 + 8 * static_cast<int>(out[written].frame.dlc);
        bits_this_window_ += bits;
        ++frames_this_window_;
        ++written;
    }
    count_ = 0;
    return written;
}

void VirtualBus::end_tick() noexcept {
    ++ticks_in_window_;
    if (ticks_in_window_ >= 1000) {
        load_permille_ = static_cast<int>((static_cast<long long>(bits_this_window_) * 1000LL) / 500000LL);
        frames_per_sec_ = frames_this_window_;
        bits_this_window_ = 0;
        frames_this_window_ = 0;
        ticks_in_window_ = 0;
    }
}

}  // namespace drivecore
