APP_CPP_DIR := $(call my-dir)
LOCAL_PATH := $(APP_CPP_DIR)

include $(APP_CPP_DIR)/hev-socks5-tunnel/Android.mk

LOCAL_PATH := $(APP_CPP_DIR)

include $(CLEAR_VARS)
LOCAL_MODULE := tunbridge
LOCAL_SRC_FILES := tun_jni.c
LOCAL_C_INCLUDES := $(APP_CPP_DIR)/hev-socks5-tunnel/src
LOCAL_SHARED_LIBRARIES := hev-socks5-tunnel
LOCAL_LDFLAGS += -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384
include $(BUILD_SHARED_LIBRARY)
