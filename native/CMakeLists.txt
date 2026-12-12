cmake_minimum_required(VERSION 3.22)
project(drivecore LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

option(DRIVECORE_ASAN "Address sanitizer" OFF)
option(DRIVECORE_UBSAN "Undefined-behavior sanitizer" OFF)
option(DRIVECORE_TSAN "Thread sanitizer (host only)" OFF)

set(DRIVECORE_SOURCES
    src/can/dbc_codec.cpp
    src/can/e2e.cpp
    src/can/ecus/encode.cpp
    src/sim/vehicle_model.cpp
    src/sim/drive_cycle.cpp
    src/bus/virtual_bus.cpp
    src/gateway/signal_store.cpp
    src/gateway/decoder.cpp
    src/alerts/alert_engine.cpp
    src/engine.cpp
)

add_library(drivecore_core STATIC ${DRIVECORE_SOURCES})
target_include_directories(drivecore_core
    PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/include
    PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}/src
        ${CMAKE_CURRENT_SOURCE_DIR}/src/can
        ${CMAKE_CURRENT_SOURCE_DIR}/src/can/ecus
        ${CMAKE_CURRENT_SOURCE_DIR}/src/sim
        ${CMAKE_CURRENT_SOURCE_DIR}/src/bus
        ${CMAKE_CURRENT_SOURCE_DIR}/src/gateway
        ${CMAKE_CURRENT_SOURCE_DIR}/src/alerts
        ${CMAKE_CURRENT_SOURCE_DIR}/src/platform
        ${CMAKE_CURRENT_SOURCE_DIR}/src/concurrency
)
target_compile_options(drivecore_core PRIVATE -Wall -Wextra -Wpedantic -Werror)

if(ANDROID)
    # NDK libc++ hides std::jthread until this is set. The types are in the headers.
    target_compile_definitions(drivecore_core PUBLIC _LIBCPP_ENABLE_EXPERIMENTAL)
    target_compile_options(drivecore_core PRIVATE -fno-exceptions -fno-rtti)
    add_library(drivecore_jni SHARED jni/jni_bridge.cpp)
    target_link_libraries(drivecore_jni PRIVATE drivecore_core)
    target_include_directories(drivecore_jni PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/include)
    target_compile_options(drivecore_jni PRIVATE -Wall -Wextra -Wpedantic -Werror -fno-exceptions -fno-rtti -fvisibility=hidden)
    set_target_properties(drivecore_jni PROPERTIES
        CXX_VISIBILITY_PRESET hidden
        VISIBILITY_INLINES_HIDDEN ON
    )
    find_library(log-lib log)
    target_link_libraries(drivecore_jni PRIVATE ${log-lib})
else()
    include(CTest)
    include(FetchContent)
    set(BUILD_GMOCK OFF CACHE BOOL "" FORCE)
    set(INSTALL_GTEST OFF CACHE BOOL "" FORCE)
    FetchContent_Declare(
        googletest
        GIT_REPOSITORY https://github.com/google/googletest.git
        GIT_TAG v1.15.2
    )
    FetchContent_MakeAvailable(googletest)
    set(BENCHMARK_ENABLE_TESTING OFF CACHE BOOL "" FORCE)
    set(BENCHMARK_ENABLE_GTEST_TESTS OFF CACHE BOOL "" FORCE)
    FetchContent_Declare(
        benchmark
        GIT_REPOSITORY https://github.com/google/benchmark.git
        GIT_TAG v1.9.1
    )
    FetchContent_MakeAvailable(benchmark)

    add_executable(drivecore_tests
        tests/spsc_ring_test.cpp
        tests/triple_buffer_test.cpp
        tests/dbc_codec_test.cpp
        tests/e2e_test.cpp
        tests/alert_engine_test.cpp
        tests/vehicle_model_test.cpp
        tests/fault_injection_test.cpp
        tests/engine_test.cpp
        tests/wire_layout_test.cpp
    )
    target_link_libraries(drivecore_tests PRIVATE drivecore_core GTest::gtest_main)
    target_include_directories(drivecore_tests PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}/src
        ${CMAKE_CURRENT_SOURCE_DIR}/src/concurrency
        ${CMAKE_CURRENT_SOURCE_DIR}/src/alerts
        ${CMAKE_CURRENT_SOURCE_DIR}/src/can
        ${CMAKE_CURRENT_SOURCE_DIR}/src/sim
    )
    target_compile_options(drivecore_tests PRIVATE -Wall -Wextra -Wpedantic -Werror)
    include(GoogleTest)
    gtest_discover_tests(drivecore_tests)

    add_executable(drivecore_bench
        tests/benchmarks/codec_bench.cpp
        tests/benchmarks/ring_bench.cpp
    )
    target_link_libraries(drivecore_bench PRIVATE drivecore_core benchmark::benchmark benchmark::benchmark_main)
    target_include_directories(drivecore_bench PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}/src/can
        ${CMAKE_CURRENT_SOURCE_DIR}/src/concurrency
    )
endif()

if(DRIVECORE_ASAN)
    target_compile_options(drivecore_core PUBLIC -fsanitize=address,undefined -fno-omit-frame-pointer -O1 -g)
    target_link_options(drivecore_core PUBLIC -fsanitize=address,undefined)
endif()
if(DRIVECORE_TSAN)
    target_compile_options(drivecore_core PUBLIC -fsanitize=thread -fno-omit-frame-pointer -O1 -g)
    target_link_options(drivecore_core PUBLIC -fsanitize=thread)
endif()
if(DRIVECORE_UBSAN AND NOT DRIVECORE_ASAN)
    target_compile_options(drivecore_core PUBLIC -fsanitize=undefined -fno-omit-frame-pointer -O1 -g)
    target_link_options(drivecore_core PUBLIC -fsanitize=undefined)
endif()
