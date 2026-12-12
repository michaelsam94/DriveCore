#pragma once

#include <atomic>
#include <cstdint>
#include <type_traits>

namespace drivecore {

// Lock-free single-writer single-reader triple buffer.
// The writer never mutates the slot the reader currently holds, so a published
// record is never torn. The reader always observes the freshest complete record
// and may skip intermediates.
template <typename T>
class TripleBuffer {
   public:
    static_assert(std::is_trivially_copyable_v<T>, "triple buffer payload must be trivially copyable");

    TripleBuffer() noexcept { state_.store(initial_state(), std::memory_order_relaxed); }

    TripleBuffer(const TripleBuffer&) = delete;
    TripleBuffer& operator=(const TripleBuffer&) = delete;

    [[nodiscard]] T& write_slot() noexcept { return slots_[writing_]; }

    void publish() noexcept {
        std::uint32_t cur = state_.load(std::memory_order_relaxed);
        for (;;) {
            const std::uint32_t held = cur & 3u;
            const std::uint32_t staged = (cur >> 2) & 3u;
            const std::uint32_t next = held | (writing_ << 2) | kFresh;
            if (state_.compare_exchange_weak(cur, next, std::memory_order_release, std::memory_order_relaxed)) {
                writing_ = staged;
                return;
            }
        }
    }

    // Stable until the next call to read_latest() on this reader.
    [[nodiscard]] const T& read_latest() noexcept {
        std::uint32_t cur = state_.load(std::memory_order_acquire);
        for (;;) {
            if ((cur & kFresh) == 0u) {
                return slots_[cur & 3u];
            }
            const std::uint32_t held = cur & 3u;
            const std::uint32_t staged = (cur >> 2) & 3u;
            const std::uint32_t next = staged | (held << 2);
            if (state_.compare_exchange_weak(cur, next, std::memory_order_acq_rel, std::memory_order_acquire)) {
                return slots_[staged];
            }
        }
    }

   private:
    static constexpr std::uint32_t kFresh = 1u << 4;

    // held = 0, staged = 1, fresh = 0. Writer owns slot 2.
    static constexpr std::uint32_t initial_state() noexcept { return 0u | (1u << 2); }

    T slots_[3]{};
    std::atomic<std::uint32_t> state_{initial_state()};
    std::uint32_t writing_{2};
};

}  // namespace drivecore
