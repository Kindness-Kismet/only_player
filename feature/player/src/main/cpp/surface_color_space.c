#include <android/data_space.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <errno.h>
#include <jni.h>

JNIEXPORT jint JNICALL
Java_one_only_player_feature_player_service_decoder_SurfaceColorSpace_setColorTransfer(
        JNIEnv *env, jobject instance, jobject surface, jint color_transfer) {
    (void) instance;
    ANativeWindow *window = ANativeWindow_fromSurface(env, surface);
    if (!window) return -EINVAL;

    int32_t data_space = ADATASPACE_SRGB;
    // 参数沿用 Media3 的 ST2084（6）与 HLG（7）传递函数编号。
    if (color_transfer == 6) data_space = ADATASPACE_BT2020_PQ;
    if (color_transfer == 7) data_space = ADATASPACE_BT2020_HLG;
    const int result = ANativeWindow_setBuffersDataSpace(window, data_space);
    ANativeWindow_release(window);
    return result;
}
