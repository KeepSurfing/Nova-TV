LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := novalab
LOCAL_SRC_FILES := novalab.c graph.c cpu.c nnapi.c
# No fast-math and no fused multiply-add behind the source's back: backends are compared with a reference.
LOCAL_CFLAGS := -std=c11 -D_GNU_SOURCE -Wall -Wextra -Werror -O2 -ffp-contract=off -fvisibility=hidden \
    -ffunction-sections -fdata-sections -flto
LOCAL_LDFLAGS := -Wl,--gc-sections -flto
# libneuralnetworks is opened at run time: it does not exist on API 26.
LOCAL_LDLIBS := -ldl
ifeq ($(TARGET_ARCH_ABI),armeabi-v7a)
LOCAL_ARM_NEON := true
LOCAL_CFLAGS += -mtune=cortex-a73
endif
include $(BUILD_SHARED_LIBRARY)
