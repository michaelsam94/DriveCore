#include "dbc_codec.h"

#include <benchmark/benchmark.h>

namespace {

void Encode(benchmark::State& state) {
    const drivecore::SignalSpec speed{0, 16, true, false, 0.01, 0.0};
    std::uint8_t data[8]{};
    for (auto _ : state) {
        benchmark::DoNotOptimize(drivecore::pack_signal(data, speed, 82.5));
        benchmark::ClobberMemory();
    }
}

void Decode(benchmark::State& state) {
    const drivecore::SignalSpec speed{0, 16, true, false, 0.01, 0.0};
    std::uint8_t data[8]{};
    (void)drivecore::pack_signal(data, speed, 82.5);
    for (auto _ : state) {
        benchmark::DoNotOptimize(drivecore::unpack_signal(data, speed));
    }
}

BENCHMARK(Encode);
BENCHMARK(Decode);

}  // namespace
