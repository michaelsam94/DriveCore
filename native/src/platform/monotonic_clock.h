#pragma once

#include <cerrno>
#include <cstdint>
#include <ctime>

#if defined(__ANDROID__)
#include <sys/resource.h>
#include <unistd.h>
#endif

namespace drivecore {

inline constexpr std::int64_t kNsPerSec = 1000000000LL;

[[nodiscard]] inline timespec mono_now() noexcept {
    timespec ts{};
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return ts;
}

[[nodiscard]] inline std::int64_t mono_ns() noexcept {
    const timespec ts = mono_now();
    return static_cast<std::int64_t>(ts.tv_sec) * kNsPerSec + static_cast<std::int64_t>(ts.tv_nsec);
}

inline void add_ns(timespec& ts, std::int64_t ns) noexcept {
    ts.tv_nsec += static_cast<long>(ns);
    while (ts.tv_nsec >= kNsPerSec) {
        ts.tv_nsec -= static_cast<long>(kNsPerSec);
        ts.tv_sec += 1;
    }
}

// Absolute-deadline sleep. Android and Linux use clock_nanosleep(TIMER_ABSTIME).
// Darwin has no clock_nanosleep, so host builds compute a relative nanosleep from
// the same absolute CLOCK_MONOTONIC deadline. Lateness is still measured against
// that deadline. See docs/DECISIONS.md.
inline void sleep_until_abs(const timespec& deadline) noexcept {
#if defined(__linux__) || defined(__ANDROID__)
    timespec remaining = deadline;
    while (clock_nanosleep(CLOCK_MONOTONIC, TIMER_ABSTIME, &remaining, nullptr) == EINTR) {
    }
#else
    const std::int64_t now = mono_ns();
    const std::int64_t target =
        static_cast<std::int64_t>(deadline.tv_sec) * kNsPerSec + static_cast<std::int64_t>(deadline.tv_nsec);
    const std::int64_t wait = target - now;
    if (wait <= 0) {
        return;
    }
    timespec rel{};
    rel.tv_sec = static_cast<time_t>(wait / kNsPerSec);
    rel.tv_nsec = static_cast<long>(wait % kNsPerSec);
    while (nanosleep(&rel, &rel) == -1 && errno == EINTR) {
    }
#endif
}

// Untrusted apps cannot use SCHED_FIFO. Best-effort nice on Android only.
// An OEM would pin a privileged real-time thread or an AIDL HAL service.
inline void raise_sim_priority() noexcept {
#if defined(__ANDROID__)
    (void)setpriority(PRIO_PROCESS, gettid(), -8);
#endif
}

}  // namespace drivecore
