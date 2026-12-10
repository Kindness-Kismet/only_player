#include <errno.h>
#include <jni.h>
#include <math.h>
#include <stdint.h>
#include <stdio.h>
#include <unistd.h>

#include <libavcodec/avcodec.h>
#include <libavformat/avformat.h>
#include <libavutil/display.h>
#include <libavutil/imgutils.h>
#include <libswscale/swscale.h>

#define JNI_METHOD(name) Java_one_only_player_feature_player_service_decoder_windows_WindowsMediaNative_##name
#define READ_BUFFER_SIZE (32 * 1024)
#define PACKET_LIMIT 512
#define PIXEL_HEADER_SIZE 3

typedef struct {
    int fd;
    int64_t start;
    int64_t length;
    int64_t position;
} ThumbnailSource;

static int read_source(void *opaque, uint8_t *data, int size) {
    ThumbnailSource *source = opaque;
    int64_t remaining = source->length - source->position;
    if (remaining == 0) return AVERROR_EOF;
    if (size > remaining) size = (int)remaining;
    ssize_t count;
    do {
        count = pread(source->fd, data, (size_t)size, source->start + source->position);
    } while (count < 0 && errno == EINTR);
    if (count < 0) return AVERROR(errno);
    if (count == 0) return AVERROR_EOF;
    source->position += count;
    return (int)count;
}

static int64_t seek_source(void *opaque, int64_t offset, int whence) {
    ThumbnailSource *source = opaque;
    int64_t base;
    switch (whence & ~AVSEEK_FORCE) {
        case AVSEEK_SIZE: return source->length;
        case SEEK_SET: base = 0; break;
        case SEEK_CUR: base = source->position; break;
        case SEEK_END: base = source->length; break;
        default: return AVERROR(EINVAL);
    }
    if (offset < -base || offset > source->length - base) return AVERROR(EINVAL);
    return source->position = base + offset;
}

static AVFrame *read_frame(AVFormatContext *format, int index, int64_t target) {
    const AVCodec *decoder = avcodec_find_decoder(AV_CODEC_ID_WMV3);
    AVCodecContext *codec = avcodec_alloc_context3(decoder);
    AVFrame *frame = av_frame_alloc();
    AVFrame *best = av_frame_alloc();
    AVPacket *packet = av_packet_alloc();
    if (!decoder || !codec || !frame || !best || !packet) goto done;
    const AVStream *stream = format->streams[index];
    if (avcodec_parameters_to_context(codec, stream->codecpar) < 0) goto done;
    codec->pkt_timebase = stream->time_base;
    codec->thread_count = 1;
    if (avcodec_open2(codec, decoder, NULL) < 0) goto done;

    // 有索引时从目标位置之前的关键帧起解，限制无索引文件的读取量。
    if (target > 0 && av_seek_frame(format, index, target, AVSEEK_FLAG_BACKWARD) < 0) {
        av_seek_frame(format, index, 0, AVSEEK_FLAG_BACKWARD);
        target = 0;
    }
    for (int i = 0; i < PACKET_LIMIT; ++i) {
        int eof = av_read_frame(format, packet) < 0;
        if (!eof && packet->stream_index != index) {
            av_packet_unref(packet);
            continue;
        }
        int sent = avcodec_send_packet(codec, eof ? NULL : packet);
        av_packet_unref(packet);
        if (sent < 0) break;
        while (avcodec_receive_frame(codec, frame) >= 0) {
            int64_t pts = frame->best_effort_timestamp;
            av_frame_unref(best);
            av_frame_move_ref(best, frame);
            if (target == 0 || pts == AV_NOPTS_VALUE || pts >= target) goto done;
        }
        if (eof) break;
    }

done:
    av_packet_free(&packet);
    av_frame_free(&frame);
    avcodec_free_context(&codec);
    if (best && best->width == 0) av_frame_free(&best);
    return best;
}

static int frame_rotation(const AVStream *stream) {
    const AVPacketSideData *side = av_packet_side_data_get(
        stream->codecpar->coded_side_data, stream->codecpar->nb_coded_side_data, AV_PKT_DATA_DISPLAYMATRIX
    );
    if (!side || side->size < 9 * sizeof(int32_t)) return 0;
    double angle = -av_display_rotation_get((const int32_t *)side->data);
    return isfinite(angle) ? (int)lround(angle) : 0;
}

static jintArray frame_pixels(JNIEnv *env, AVFormatContext *format, AVStream *stream, AVFrame *frame, int max_size) {
    AVRational aspect = av_guess_sample_aspect_ratio(format, stream, frame);
    double display_width = frame->width * (aspect.num > 0 && aspect.den > 0 ? av_q2d(aspect) : 1.0);
    double scale = fmin(1.0, max_size / fmax(display_width, frame->height));
    int width = (int)fmax(1.0, round(display_width * scale));
    int height = (int)fmax(1.0, round(frame->height * scale));
    struct SwsContext *scaler = sws_getContext(
        frame->width, frame->height, frame->format, width, height, AV_PIX_FMT_BGRA, SWS_BILINEAR, NULL, NULL, NULL
    );
    if (!scaler) return NULL;
    jintArray pixels = NULL;
    uint8_t *planes[4] = {0};
    int strides[4];
    if (av_image_alloc(planes, strides, width, height, AV_PIX_FMT_BGRA, 32) < 0) goto done;
    int space = frame->colorspace == AVCOL_SPC_BT709 ||
        (frame->colorspace == AVCOL_SPC_UNSPECIFIED && frame->width >= 1280) ? SWS_CS_ITU709 : SWS_CS_ITU601;
    const int *coefficients = sws_getCoefficients(space);
    sws_setColorspaceDetails(scaler, coefficients, frame->color_range == AVCOL_RANGE_JPEG,
        coefficients, 1, 0, 1 << 16, 1 << 16);
    if (sws_scale(scaler, (const uint8_t *const *)frame->data, frame->linesize, 0, frame->height, planes, strides) != height) {
        goto done;
    }

    // Android 目标 ABI 为小端，BGRA 字节顺序对应 Bitmap 的 ARGB 整数。
    pixels = (*env)->NewIntArray(env, PIXEL_HEADER_SIZE + width * height);
    if (pixels) {
        jint header[] = {width, height, frame_rotation(stream)};
        (*env)->SetIntArrayRegion(env, pixels, 0, PIXEL_HEADER_SIZE, header);
        for (int y = 0; y < height; ++y) {
            (*env)->SetIntArrayRegion(env, pixels, PIXEL_HEADER_SIZE + y * width, width,
                (const jint *)(planes[0] + (ptrdiff_t)y * strides[0]));
        }
    }

done:
    av_freep(&planes[0]);
    sws_freeContext(scaler);
    return pixels;
}

JNIEXPORT jintArray JNICALL JNI_METHOD(thumbnailPixels)(
    JNIEnv *env, jobject owner, jint fd, jlong start, jlong length, jlong time_ms, jfloat fraction, jint max_size
) {
    (void)owner;
    if (fd < 0 || start < 0 || length <= 0 || start > INT64_MAX - length || max_size <= 0 || max_size > 512) return NULL;
    ThumbnailSource source = {fd, start, length, 0};
    AVFormatContext *format = avformat_alloc_context();
    uint8_t *buffer = av_malloc(READ_BUFFER_SIZE);
    AVIOContext *input = buffer ? avio_alloc_context(buffer, READ_BUFFER_SIZE, 0, &source, read_source, NULL, seek_source) : NULL;
    AVFrame *frame = NULL;
    jintArray result = NULL;
    if (!input || !format) goto done;
    format->pb = input;
    format->flags |= AVFMT_FLAG_CUSTOM_IO;
    if (avformat_open_input(&format, NULL, av_find_input_format("matroska"), NULL) < 0) goto done;
    int index = av_find_best_stream(format, AVMEDIA_TYPE_VIDEO, -1, -1, NULL, 0);
    if (index < 0) goto done;
    AVStream *stream = format->streams[index];
    if (stream->codecpar->codec_id != AV_CODEC_ID_WMV3) goto done;
    int64_t timestamp = time_ms >= 0 ? av_rescale_q(time_ms, (AVRational){1, 1000}, stream->time_base) : 0;
    if (time_ms < 0 && fraction > 0 && fraction <= 1 && format->duration > 0) {
        timestamp = av_rescale_q((int64_t)((double)fraction * (format->duration - 1)), AV_TIME_BASE_Q, stream->time_base);
    }
    frame = read_frame(format, index, timestamp);
    if (frame) result = frame_pixels(env, format, stream, frame, max_size);

done:
    av_frame_free(&frame);
    avformat_close_input(&format);
    if (input) {
        av_freep(&input->buffer);
        avio_context_free(&input);
    } else {
        av_free(buffer);
    }
    return result;
}
