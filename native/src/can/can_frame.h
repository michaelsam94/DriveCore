#pragma once

#include <array>
#include <cstdint>

namespace drivecore {

struct CanFrame {
    std::uint32_t id{0};
    std::uint8_t dlc{8};
    std::uint8_t flags{0};
    std::array<std::uint8_t, 8> data{};
};

}  // namespace drivecore
