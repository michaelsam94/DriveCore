#include "drivecore/engine.h"

#include <jni.h>

#include <cstdint>
#include <cstring>

namespace {

drivecore::Engine* from_handle(jlong handle) { return reinterpret_cast<drivecore::Engine*>(handle); }

constexpr int kEinval = -22;

jlong native_create(JNIEnv*, jclass, jlong seed) {
    auto engine = drivecore::Engine::create(static_cast<std::uint64_t>(seed));
    return reinterpret_cast<jlong>(engine.release());
}

void native_destroy(JNIEnv*, jclass, jlong handle) {
    drivecore::Engine* engine = from_handle(handle);
    delete engine;
}

void native_start(JNIEnv*, jclass, jlong handle) {
    if (auto* engine = from_handle(handle)) {
        engine->start();
    }
}

void native_stop(JNIEnv*, jclass, jlong handle) {
    if (auto* engine = from_handle(handle)) {
        engine->stop();
    }
}

jint native_load_scenario(JNIEnv* env, jclass, jlong handle, jobject buffer, jint rows) {
    auto* engine = from_handle(handle);
    if (engine == nullptr || buffer == nullptr || rows < 0) {
        return kEinval;
    }
    void* addr = env->GetDirectBufferAddress(buffer);
    const jlong cap = env->GetDirectBufferCapacity(buffer);
    if (addr == nullptr || cap < static_cast<jlong>(sizeof(drivecore::ScenarioRow)) * rows) {
        return kEinval;
    }
    return engine->load_scenario(static_cast<const drivecore::ScenarioRow*>(addr), rows);
}

void native_set_external(JNIEnv*, jclass, jlong handle, jfloat speed, jint gear) {
    if (auto* engine = from_handle(handle)) {
        engine->set_external_inputs(speed, gear);
    }
}

void native_clear_external(JNIEnv*, jclass, jlong handle) {
    if (auto* engine = from_handle(handle)) {
        engine->clear_external_inputs();
    }
}

void native_set_mode(JNIEnv*, jclass, jlong handle, jint mode) {
    if (auto* engine = from_handle(handle)) {
        engine->set_run_mode(mode);
    }
}

jint native_set_policy(JNIEnv* env, jclass, jlong handle, jobject buffer) {
    auto* engine = from_handle(handle);
    if (engine == nullptr || buffer == nullptr) {
        return kEinval;
    }
    void* addr = env->GetDirectBufferAddress(buffer);
    const jlong cap = env->GetDirectBufferCapacity(buffer);
    if (addr == nullptr || cap < static_cast<jlong>(sizeof(drivecore::AlertPolicyWire))) {
        return kEinval;
    }
    drivecore::AlertPolicyWire policy{};
    std::memcpy(&policy, addr, sizeof(policy));
    engine->set_alert_policy(policy);
    return 0;
}

void native_set_climate(JNIEnv*, jclass, jlong handle, jfloat setpoint, jint fan, jint ac_on) {
    if (auto* engine = from_handle(handle)) {
        engine->set_climate(setpoint, fan, ac_on);
    }
}

void native_inject_fault(JNIEnv*, jclass, jlong handle, jint type, jfloat param) {
    if (auto* engine = from_handle(handle)) {
        engine->inject_fault(type, param);
    }
}

void native_set_monitor(JNIEnv*, jclass, jlong handle, jboolean attached) {
    if (auto* engine = from_handle(handle)) {
        engine->set_monitor_attached(attached == JNI_TRUE);
    }
}

jlong native_read_snapshot(JNIEnv* env, jclass, jlong handle, jobject buffer) {
    auto* engine = from_handle(handle);
    if (engine == nullptr || buffer == nullptr) {
        return kEinval;
    }
    void* addr = env->GetDirectBufferAddress(buffer);
    const jlong cap = env->GetDirectBufferCapacity(buffer);
    if (addr == nullptr || cap < static_cast<jlong>(sizeof(drivecore::VehicleSnapshotWire))) {
        return kEinval;
    }
    auto* dst = static_cast<drivecore::VehicleSnapshotWire*>(addr);
    return static_cast<jlong>(engine->read_snapshot(*dst));
}

jint native_drain_frames(JNIEnv* env, jclass, jlong handle, jobject buffer, jint max) {
    auto* engine = from_handle(handle);
    if (engine == nullptr || buffer == nullptr || max <= 0) {
        return kEinval;
    }
    void* addr = env->GetDirectBufferAddress(buffer);
    const jlong cap = env->GetDirectBufferCapacity(buffer);
    if (addr == nullptr || cap < static_cast<jlong>(sizeof(drivecore::CanRecord)) * max) {
        return kEinval;
    }
    return engine->drain_frames(static_cast<drivecore::CanRecord*>(addr), max);
}

jint native_drain_alerts(JNIEnv* env, jclass, jlong handle, jobject buffer, jint max) {
    auto* engine = from_handle(handle);
    if (engine == nullptr || buffer == nullptr || max <= 0) {
        return kEinval;
    }
    void* addr = env->GetDirectBufferAddress(buffer);
    const jlong cap = env->GetDirectBufferCapacity(buffer);
    if (addr == nullptr || cap < static_cast<jlong>(sizeof(drivecore::AlertEventWire)) * max) {
        return kEinval;
    }
    return engine->drain_alerts(static_cast<drivecore::AlertEventWire*>(addr), max);
}

jint native_drain_logs(JNIEnv* env, jclass, jlong handle, jobject buffer, jint max) {
    auto* engine = from_handle(handle);
    if (engine == nullptr || buffer == nullptr || max <= 0) {
        return kEinval;
    }
    void* addr = env->GetDirectBufferAddress(buffer);
    const jlong cap = env->GetDirectBufferCapacity(buffer);
    if (addr == nullptr || cap < drivecore::kLogTextBytes) {
        return kEinval;
    }
    return engine->drain_logs(static_cast<char*>(addr), static_cast<int>(cap), max);
}

void native_read_stats(JNIEnv* env, jclass, jlong handle, jlongArray dst) {
    auto* engine = from_handle(handle);
    if (engine == nullptr || dst == nullptr) {
        return;
    }
    const jsize len = env->GetArrayLength(dst);
    if (len < drivecore::kStatsCount) {
        return;
    }
    jlong* elements = env->GetLongArrayElements(dst, nullptr);
    if (elements == nullptr) {
        return;
    }
    engine->read_stats(reinterpret_cast<std::int64_t*>(elements), len);
    env->ReleaseLongArrayElements(dst, elements, 0);
    if (env->ExceptionCheck()) {
        return;
    }
}

void native_wire_layout(JNIEnv* env, jclass, jintArray dst) {
    if (dst == nullptr) {
        return;
    }
    const jsize len = env->GetArrayLength(dst);
    if (len < drivecore::kWireLayoutCount) {
        return;
    }
    drivecore::WireLayout layout{};
    drivecore::fill_wire_layout(layout);
    const jint values[drivecore::kWireLayoutCount] = {
        layout.snapshot_bytes,    layout.can_bytes,         layout.alert_bytes,      layout.policy_bytes,
        layout.scenario_row_bytes, layout.can_off_timestamp, layout.can_off_id,       layout.can_off_dlc,
        layout.can_off_flags,      layout.can_off_data,      layout.snap_off_sequence, layout.snap_off_speed,
        layout.snap_off_gear,      layout.snap_off_soc,      layout.alert_off_type,   layout.alert_off_severity,
        layout.alert_off_value,
    };
    env->SetIntArrayRegion(dst, 0, drivecore::kWireLayoutCount, values);
    if (env->ExceptionCheck()) {
        return;
    }
}

const JNINativeMethod kMethods[] = {
    {"nativeCreate", "(J)J", reinterpret_cast<void*>(native_create)},
    {"nativeDestroy", "(J)V", reinterpret_cast<void*>(native_destroy)},
    {"nativeStart", "(J)V", reinterpret_cast<void*>(native_start)},
    {"nativeStop", "(J)V", reinterpret_cast<void*>(native_stop)},
    {"nativeLoadScenario", "(JLjava/nio/ByteBuffer;I)I", reinterpret_cast<void*>(native_load_scenario)},
    {"nativeSetExternalInputs", "(JFI)V", reinterpret_cast<void*>(native_set_external)},
    {"nativeClearExternalInputs", "(J)V", reinterpret_cast<void*>(native_clear_external)},
    {"nativeSetRunMode", "(JI)V", reinterpret_cast<void*>(native_set_mode)},
    {"nativeSetAlertPolicy", "(JLjava/nio/ByteBuffer;)I", reinterpret_cast<void*>(native_set_policy)},
    {"nativeSetClimate", "(JFII)V", reinterpret_cast<void*>(native_set_climate)},
    {"nativeInjectFault", "(JIF)V", reinterpret_cast<void*>(native_inject_fault)},
    {"nativeSetMonitorAttached", "(JZ)V", reinterpret_cast<void*>(native_set_monitor)},
    {"nativeReadSnapshot", "(JLjava/nio/ByteBuffer;)J", reinterpret_cast<void*>(native_read_snapshot)},
    {"nativeDrainFrames", "(JLjava/nio/ByteBuffer;I)I", reinterpret_cast<void*>(native_drain_frames)},
    {"nativeDrainAlerts", "(JLjava/nio/ByteBuffer;I)I", reinterpret_cast<void*>(native_drain_alerts)},
    {"nativeDrainLogs", "(JLjava/nio/ByteBuffer;I)I", reinterpret_cast<void*>(native_drain_logs)},
    {"nativeReadStats", "(J[J)V", reinterpret_cast<void*>(native_read_stats)},
    {"nativeWireLayout", "([I)V", reinterpret_cast<void*>(native_wire_layout)},
};

}  // namespace

extern "C" JNIEXPORT jint JNI_OnLoad(JavaVM* vm, void*) {
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK || env == nullptr) {
        return JNI_ERR;
    }
    jclass cls = env->FindClass("tech/softera/drivecore/telemetry/NativeEngine");
    if (cls == nullptr) {
        return JNI_ERR;
    }
    if (env->RegisterNatives(cls, kMethods, sizeof(kMethods) / sizeof(kMethods[0])) != 0) {
        return JNI_ERR;
    }
    return JNI_VERSION_1_6;
}
