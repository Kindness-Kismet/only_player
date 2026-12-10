package io.github.anilbeesetti.nextlib.media3ext.ffdecoder;

import androidx.media3.common.util.UnstableApi;
import androidx.media3.decoder.DecoderException;
import androidx.media3.decoder.DecoderInputBuffer;
import androidx.media3.decoder.DecoderOutputBuffer;
import java.lang.reflect.Array;

// 复用锁定版本 Nextlib 的输入队列与 EOS 排空逻辑。
@UnstableApi
public abstract class DrainingDecoderAdapter<O extends DecoderOutputBuffer, E extends DecoderException>
        extends DrainingDecoder<DecoderInputBuffer, O, E> {
    protected DrainingDecoderAdapter(int bufferCount, Class<O> outputType) {
        super(new DecoderInputBuffer[bufferCount], newOutputArray(outputType, bufferCount));
    }

    @SuppressWarnings("unchecked")
    private static <T> T[] newOutputArray(Class<T> type, int size) {
        return (T[]) Array.newInstance(type, size);
    }
}
