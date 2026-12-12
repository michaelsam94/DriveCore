#pragma once

#include "can_frame.h"
#include "e2e.h"
#include "signal_store.h"

namespace drivecore {

class GatewayDecoder {
   public:
    void reset() noexcept;
    void on_frame(const CanFrame& frame, std::uint64_t time_ms, const AlertPolicyWire& policy) noexcept;
    void refresh(std::uint64_t time_ms, const AlertPolicyWire& policy) noexcept;

    [[nodiscard]] SignalStore& store() noexcept { return store_; }
    [[nodiscard]] const SignalStore& store() const noexcept { return store_; }
    [[nodiscard]] bool e2e_failed() const noexcept { return vcu_e2e_.failed || imu_e2e_.failed; }

   private:
    SignalStore store_{};
    E2eChecker vcu_e2e_{};
    E2eChecker imu_e2e_{};
};

}  // namespace drivecore
