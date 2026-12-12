#pragma once

#include <atomic>
#include <cstddef>
#include <type_traits>

namespace drivecore {

// Single-producer single-consumer ring. Capacity is the number of slots (power of two).
// head/tail are monotonic counters. Overflow is reported to the caller (drop-newest).
template <typename T, std::size_t Capacity>
class SpscRing {
   public:
    static_assert(Capacity >= 2 && (Capacity & (Capacity - 1)) == 0, "capacity must be a power of two");
    static_assert(std::is_trivially_copyable_v<T>, "SPSC payload must be trivially copyable");

    SpscRing() = default;
    SpscRing(const SpscRing&) = delete;
    SpscRing& operator=(const SpscRing&) = delete;

    [[nodiscard]] bool try_push(const T& item) noexcept {
        const std::size_t tail = producer_.tail.load(std::memory_order_relaxed);
        if (tail - producer_.cached_head == Capacity) {
            producer_.cached_head = consumer_.head.load(std::memory_order_acquire);
            if (tail - producer_.cached_head == Capacity) {
                return false;
            }
        }
        slots_[tail & (Capacity - 1)] = item;
        producer_.tail.store(tail + 1, std::memory_order_release);
        return true;
    }

    [[nodiscard]] bool try_pop(T& out) noexcept {
        const std::size_t head = consumer_.head.load(std::memory_order_relaxed);
        if (head == consumer_.cached_tail) {
            consumer_.cached_tail = producer_.tail.load(std::memory_order_acquire);
            if (head == consumer_.cached_tail) {
                return false;
            }
        }
        out = slots_[head & (Capacity - 1)];
        consumer_.head.store(head + 1, std::memory_order_release);
        return true;
    }

    // Approximate occupancy. Safe to call from either side; not a synchronization point.
    [[nodiscard]] std::size_t size_approx() const noexcept {
        const std::size_t tail = producer_.tail.load(std::memory_order_acquire);
        const std::size_t head = consumer_.head.load(std::memory_order_acquire);
        return tail - head;
    }

    [[nodiscard]] static constexpr std::size_t capacity() noexcept { return Capacity; }

   private:
    struct alignas(64) ProducerSide {
        std::atomic<std::size_t> tail{0};
        std::size_t cached_head{0};
    };
    struct alignas(64) ConsumerSide {
        std::atomic<std::size_t> head{0};
        std::size_t cached_tail{0};
    };

    ProducerSide producer_{};
    ConsumerSide consumer_{};
    T slots_[Capacity]{};
};

}  // namespace drivecore
