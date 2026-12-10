#include <android/hardware_buffer.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <stdint.h>
#include <string.h>

#include <libavcodec/avcodec.h>
#include <libavutil/imgutils.h>
#include <libavutil/mem.h>
#include <libswresample/swresample.h>
#include <libswscale/swscale.h>

#define JNI_METHOD(name) Java_one_only_player_feature_player_service_decoder_windows_WindowsMediaNative_##name
#define RGBA_FORMAT AHARDWAREBUFFER_FORMAT_R8G8B8A8_UNORM
#define SWS_PLANE_PADDING_BYTES 16

enum ReceiveResult { NEED_INPUT, FRAME, END };
// 与 Media3 的 VideoDecoderOutputBuffer 色彩空间值对应。
enum ColorSpace { BT601 = 1, BT709 = 2, BT2020 = 3 };

typedef struct {
    AVCodecContext *codec;
    AVPacket *packet;
    AVFrame *frame;
    SwrContext *resampler;
    struct SwsContext *scaler;
    ANativeWindow *window;
} Decoder;

static Decoder *decoder_from(jlong handle) {
    return (Decoder *)(intptr_t)handle;
}

static void release_decoder(Decoder *decoder) {
    if (decoder->window) ANativeWindow_release(decoder->window);
    sws_freeContext(decoder->scaler);
    swr_free(&decoder->resampler);
    avcodec_free_context(&decoder->codec);
    av_packet_free(&decoder->packet);
    av_frame_free(&decoder->frame);
    av_free(decoder);
}

JNIEXPORT jlong JNICALL JNI_METHOD(open)(
    JNIEnv *env, jobject owner, jboolean video, jint first, jint second, jint bit_rate, jint block_align, jbyteArray extra
) {
    (void)owner;
    const AVCodec *codec = avcodec_find_decoder(video ? AV_CODEC_ID_WMV3 : AV_CODEC_ID_WMAV2);
    if (!codec) return 0;

    Decoder *decoder = av_mallocz(sizeof(*decoder));
    if (!decoder) return 0;
    decoder->codec = avcodec_alloc_context3(codec);
    decoder->packet = av_packet_alloc();
    decoder->frame = av_frame_alloc();
    AVCodecContext *context = decoder->codec;
    if (!context || !decoder->packet || !decoder->frame) goto fail;

    context->pkt_timebase = (AVRational){1, 1000000};
    if (video) {
        context->width = first;
        context->height = second;
    } else {
        context->sample_rate = first;
        av_channel_layout_default(&context->ch_layout, second);
        context->bit_rate = bit_rate;
        context->block_align = block_align;
    }
    int extra_size = (*env)->GetArrayLength(env, extra);
    if (extra_size > 0) {
        context->extradata = av_mallocz((size_t)extra_size + AV_INPUT_BUFFER_PADDING_SIZE);
        if (!context->extradata) goto fail;
        context->extradata_size = extra_size;
        (*env)->GetByteArrayRegion(env, extra, 0, extra_size, (jbyte *)context->extradata);
        if ((*env)->ExceptionCheck(env)) goto fail;
    }
    if (avcodec_open2(context, codec, NULL) < 0) goto fail;
    return (jlong)(intptr_t)decoder;

fail:
    release_decoder(decoder);
    return 0;
}

JNIEXPORT jint JNICALL JNI_METHOD(send)(
    JNIEnv *env, jobject owner, jlong handle, jobject input, jint offset, jint size, jlong time_us
) {
    (void)owner;
    Decoder *decoder = decoder_from(handle);
    if (!input) return avcodec_send_packet(decoder->codec, NULL);

    const uint8_t *data = (*env)->GetDirectBufferAddress(env, input);
    if (!data || offset < 0 || size <= 0 || (jlong)offset + size > (*env)->GetDirectBufferCapacity(env, input)) {
        return AVERROR(EINVAL);
    }
    int result = av_new_packet(decoder->packet, size);
    if (result < 0) return result;
    memcpy(decoder->packet->data, data + offset, size);
    decoder->packet->pts = time_us;
    result = avcodec_send_packet(decoder->codec, decoder->packet);
    av_packet_unref(decoder->packet);
    return result;
}

static int frame_colorspace(const AVFrame *frame) {
    switch (frame->colorspace) {
        case AVCOL_SPC_BT709: return BT709;
        case AVCOL_SPC_BT2020_NCL:
        case AVCOL_SPC_BT2020_CL: return BT2020;
        default: return BT601;
    }
}

JNIEXPORT jint JNICALL JNI_METHOD(receive)(JNIEnv *env, jobject owner, jlong handle, jlongArray info) {
    (void)owner;
    Decoder *decoder = decoder_from(handle);
    AVFrame *frame = decoder->frame;
    int result = avcodec_receive_frame(decoder->codec, frame);
    if (result == AVERROR(EAGAIN)) return NEED_INPUT;
    if (result == AVERROR_EOF) return END;
    if (result < 0) return result;

    int64_t pts = frame->best_effort_timestamp == AV_NOPTS_VALUE ? frame->pts : frame->best_effort_timestamp;
    jlong values[] = {pts, frame->width, frame->height, frame_colorspace(frame)};
    if (decoder->codec->codec_type == AVMEDIA_TYPE_AUDIO) values[1] = frame->nb_samples;
    (*env)->SetLongArrayRegion(env, info, 0, 4, values);
    return FRAME;
}

JNIEXPORT jint JNICALL JNI_METHOD(copyAudio)(JNIEnv *env, jobject owner, jlong handle, jobject output) {
    (void)owner;
    Decoder *decoder = decoder_from(handle);
    const AVFrame *frame = decoder->frame;
    AVCodecContext *codec = decoder->codec;
    int channels = frame->ch_layout.nb_channels;
    if (channels != codec->ch_layout.nb_channels || frame->sample_rate != codec->sample_rate) {
        return AVERROR_INVALIDDATA;
    }
    uint8_t *data = (*env)->GetDirectBufferAddress(env, output);
    int needed = av_samples_get_buffer_size(NULL, channels, frame->nb_samples, AV_SAMPLE_FMT_S16, 1);
    if (!data || needed < 0 || needed > (*env)->GetDirectBufferCapacity(env, output)) return AVERROR(EINVAL);

    if (!decoder->resampler) {
        int result = swr_alloc_set_opts2(
            &decoder->resampler, &codec->ch_layout, AV_SAMPLE_FMT_S16, frame->sample_rate,
            &frame->ch_layout, frame->format, frame->sample_rate, 0, NULL
        );
        if (result < 0) return result;
        result = swr_init(decoder->resampler);
        if (result < 0) return result;
    }
    int samples = swr_convert(
        decoder->resampler, &data, frame->nb_samples, (const uint8_t **)frame->extended_data, frame->nb_samples
    );
    return samples < 0 ? samples : samples * channels * (int)sizeof(int16_t);
}

static int fill_video_planes(
    JNIEnv *env, jobject buffer, int width, int height, const int strides[4], uint8_t *planes[4]
) {
    if (width <= 0 || height <= 0 ||
        strides[0] - (int64_t)width < SWS_PLANE_PADDING_BYTES ||
        strides[1] - ((int64_t)width + 1) / 2 < SWS_PLANE_PADDING_BYTES) {
        return AVERROR(EINVAL);
    }
    uint8_t *data = (*env)->GetDirectBufferAddress(env, buffer);
    int needed = av_image_fill_pointers(planes, AV_PIX_FMT_YUV420P, height, NULL, strides);
    if (!data || needed < 0 || needed > (*env)->GetDirectBufferCapacity(env, buffer)) return AVERROR(EINVAL);
    return av_image_fill_pointers(planes, AV_PIX_FMT_YUV420P, height, data, strides);
}

static void copy_plane(
    uint8_t *dst, int dst_stride, const uint8_t *src, int src_stride, int width, int height, int rotation
) {
    if (rotation == 0) {
        av_image_copy_plane(dst, dst_stride, src, src_stride, width, height);
        return;
    }
    for (int y = 0; y < height; ++y) {
        const uint8_t *row = src + (ptrdiff_t)y * src_stride;
        for (int x = 0; x < width; ++x) {
            ptrdiff_t target = rotation == 90 ? (ptrdiff_t)x * dst_stride + height - 1 - y
                : rotation == 180 ? (ptrdiff_t)(height - 1 - y) * dst_stride + width - 1 - x
                : (ptrdiff_t)(width - 1 - x) * dst_stride + y;
            dst[target] = row[x];
        }
    }
}

JNIEXPORT jint JNICALL JNI_METHOD(copyVideo)(
    JNIEnv *env, jobject owner, jlong handle, jobject output, jint rotation, jint luma_stride, jint chroma_stride
) {
    (void)owner;
    const AVFrame *frame = decoder_from(handle)->frame;
    if (frame->format != AV_PIX_FMT_YUV420P) return AVERROR(ENOSYS);

    int width = frame->width;
    int height = frame->height;
    int swaps_dimensions = rotation == 90 || rotation == 270;
    int strides[4] = {luma_stride, chroma_stride, chroma_stride, 0};
    uint8_t *planes[4];
    int result = fill_video_planes(env, output, swaps_dimensions ? height : width,
        swaps_dimensions ? width : height, strides, planes);
    if (result < 0) return result;

    for (int plane = 0; plane < 3; ++plane) {
        copy_plane(planes[plane], strides[plane], frame->data[plane], frame->linesize[plane], width, height, rotation);
        if (plane == 0) {
            width = (width + 1) / 2;
            height = (height + 1) / 2;
        }
    }
    return 0;
}

JNIEXPORT jint JNICALL JNI_METHOD(drawVideo)(
    JNIEnv *env, jobject owner, jlong handle, jobject surface, jobject pixels,
    jint width, jint height, jint luma_stride, jint chroma_stride, jint color_space, jboolean full_range
) {
    (void)owner;
    Decoder *decoder = decoder_from(handle);
    int strides[4] = {luma_stride, chroma_stride, chroma_stride, 0};
    uint8_t *planes[4];
    int result = fill_video_planes(env, pixels, width, height, strides, planes);
    if (result < 0) return result;

    ANativeWindow *window = ANativeWindow_fromSurface(env, surface);
    if (!window) return AVERROR(EINVAL);
    if (decoder->window != window) {
        if (decoder->window) ANativeWindow_release(decoder->window);
        decoder->window = window;
    } else {
        ANativeWindow_release(window);
    }
    if (ANativeWindow_getWidth(window) != width || ANativeWindow_getHeight(window) != height ||
        ANativeWindow_getFormat(window) != RGBA_FORMAT) {
        result = ANativeWindow_setBuffersGeometry(window, width, height, RGBA_FORMAT);
        if (result < 0) return result;
    }
    decoder->scaler = sws_getCachedContext(
        decoder->scaler, width, height, AV_PIX_FMT_YUV420P, width, height, AV_PIX_FMT_RGBA, SWS_BILINEAR, NULL, NULL, NULL
    );
    if (!decoder->scaler) return AVERROR(ENOMEM);
    const int *matrix = sws_getCoefficients(color_space == BT709 ? SWS_CS_ITU709
        : color_space == BT2020 ? SWS_CS_BT2020 : SWS_CS_ITU601);
    result = sws_setColorspaceDetails(decoder->scaler, matrix, full_range, matrix, 1, 0, 1 << 16, 1 << 16);
    if (result < 0) return result;

    ANativeWindow_Buffer buffer;
    result = ANativeWindow_lock(window, &buffer, NULL);
    if (result < 0) return result;
    if (buffer.width < width || buffer.height < height || buffer.stride < width || buffer.format != RGBA_FORMAT) {
        ANativeWindow_unlockAndPost(window);
        return AVERROR_EXTERNAL;
    }
    uint8_t *output[] = {buffer.bits, NULL, NULL, NULL};
    int output_strides[] = {buffer.stride * 4, 0, 0, 0};
    result = sws_scale(decoder->scaler, (const uint8_t *const *)planes, strides, 0, height, output, output_strides);
    int posted = ANativeWindow_unlockAndPost(window);
    return result == height ? posted : AVERROR_EXTERNAL;
}

JNIEXPORT void JNICALL JNI_METHOD(flush)(JNIEnv *env, jobject owner, jlong handle) {
    (void)env;
    (void)owner;
    Decoder *decoder = decoder_from(handle);
    avcodec_flush_buffers(decoder->codec);
    av_frame_unref(decoder->frame);
    swr_free(&decoder->resampler);
}

JNIEXPORT void JNICALL JNI_METHOD(close)(JNIEnv *env, jobject owner, jlong handle) {
    (void)env;
    (void)owner;
    release_decoder(decoder_from(handle));
}
