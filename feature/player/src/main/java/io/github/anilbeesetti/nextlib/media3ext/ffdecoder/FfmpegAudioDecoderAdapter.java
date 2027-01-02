package io.github.anilbeesetti.nextlib.media3ext.ffdecoder;

import androidx.annotation.Nullable;
import androidx.media3.common.Format;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.decoder.DecoderInputBuffer;
import androidx.media3.decoder.SimpleDecoderOutputBuffer;

// 复用 Nextlib 包内私有 FfmpegAudioDecoder，避免反射并支持 AC-3/DTS 等音轨。
@UnstableApi
public final class FfmpegAudioDecoderAdapter {
    private static final int NUM_BUFFERS = 4;
    private static final int DEFAULT_INPUT_BUFFER_SIZE = 5760;

    private final FfmpegAudioDecoder delegate;

    public FfmpegAudioDecoderAdapter(Format format, boolean outputFloat) throws FfmpegDecoderException {
        this.delegate = new FfmpegAudioDecoder(
                format,
                NUM_BUFFERS,
                NUM_BUFFERS,
                DEFAULT_INPUT_BUFFER_SIZE,
                outputFloat
        );
    }

    public static boolean supportsFormat(@Nullable String mimeType) {
        return mimeType != null && FfmpegLibrary.supportsFormat(mimeType);
    }

    @Nullable
    public DecoderInputBuffer dequeueInputBuffer() throws FfmpegDecoderException {
        return delegate.dequeueInputBuffer();
    }

    public void queueInputBuffer(DecoderInputBuffer inputBuffer) throws FfmpegDecoderException {
        delegate.queueInputBuffer(inputBuffer);
    }

    @Nullable
    public SimpleDecoderOutputBuffer dequeueOutputBuffer() throws FfmpegDecoderException {
        return delegate.dequeueOutputBuffer();
    }

    public void flush() {
        delegate.flush();
    }

    public int getSampleRate() {
        return delegate.getSampleRate();
    }

    public int getChannelCount() {
        return delegate.getChannelCount();
    }

    public int getEncoding() {
        return delegate.getEncoding();
    }

    public void release() {
        delegate.release();
    }
}
