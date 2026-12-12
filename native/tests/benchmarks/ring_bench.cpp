#include "spsc_ring.h"

#include <benchmark/benchmark.h>

#include <cstdint>

namespace {

void PushPop(benchmark::State& state) {
    drivecore::SpscRing<std::uint64_t, 1024> ring;
    std::uint64_t value = 0;
    for (auto _ : state) {
        if (!ring.try_push(value)) {
            std::uint64_t out = 0;
            (void)ring.try_pop(out);
            (void)ring.try_push(value);
        }
        ++value;
    }
}

BENCHMARK(PushPop);

}  // namespace
