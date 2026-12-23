#include <jni.h>
#include <stddef.h>
#include "hev-main.h"

JNIEXPORT jint JNICALL
JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)vm;
    (void)reserved;
    return JNI_VERSION_1_6;
}

JNIEXPORT jint JNICALL
Java_io_ripper_vergemobile_vpn_TunBridge_nativeStartTunnel(
    JNIEnv *env,
    jobject thiz,
    jstring config_path,
    jint tun_fd
) {
    (void)thiz;
    const char *path = (*env)->GetStringUTFChars(env, config_path, NULL);
    if (path == NULL) {
        return -1;
    }
    int rc = hev_socks5_tunnel_main_from_file(path, (int)tun_fd);
    (*env)->ReleaseStringUTFChars(env, config_path, path);
    return (jint)rc;
}

JNIEXPORT void JNICALL
Java_io_ripper_vergemobile_vpn_TunBridge_nativeStopTunnel(
    JNIEnv *env,
    jobject thiz
) {
    (void)env;
    (void)thiz;
    hev_socks5_tunnel_quit();
}
