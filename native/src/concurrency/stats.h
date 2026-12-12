#pragma once

#include <algorithm>
#include <atomic>
#include <cstdint>
#include <cstddef>

namespace drivecore {

// Fixed histogram of lateness in microseconds. Writer uses relaxed atomics only.
class LatencyHistogram {
   public:
    static constexpr int kBins = 64;

    void record_ns(std::int64_t late_ns) noexcept {
        const std::uint64_t us = late_ns > 0 ? static_cast<std::uint64_t>(late_ns / 1000) : 0ull;
        const std::size_t bin = us >= static_cast<std::uint64_t>(kBins) ? static_cast<std::size_t>(kBins - 1)
                                                                        : static_cast<std::size_t>(us);
        bins_[bin].fetch_add(1, std::memory_order_relaxed);
        std::uint64_t prev = max_us_.load(std::memory_order_relaxed);
        while (us > prev && !max_us_.compare_exchange_weak(prev, us, std::memory_order_relaxed)) {
        }
        count_.fetch_add(1, std::memory_order_relaxed);
    }

    [[nodiscard]] std::uint64_t max_us() const noexcept { return max_us_.load(std::memory_order_relaxed); }

    [[nodiscard]] std::uint64_t percentile_us(int percentile) const noexcept {
        const std::uint64_t total = count_.load(std::memory_order_relaxed);
        if (total == 0) {
            return 0;
        }
        const std::uint64_t target =
            std::max<std::uint64_t>(1, (total * static_cast<std::uint64_t>(percentile) + 99) / 100);
        std::uint64_t acc = 0;
        for (int i = 0; i < kBins; ++i) {
            acc += bins_[static_cast<std::size_t>(i)].load(std::memory_order_relaxed);
            if (acc >= target) {
                return static_cast<std::uint64_t>(i);
            }
        }
        return static_cast<std::uint64_t>(kBins - 1);
    }

   private:
    std::atomic<std::uint32_t> bins_[kBins]{};
    std::atomic<std::uint64_t> max_us_{0};
    std::atomic<std::uint64_t> count_{0};
};

}  // namespace drivecore
