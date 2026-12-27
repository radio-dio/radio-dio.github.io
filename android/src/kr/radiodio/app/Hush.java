package kr.radiodio.app;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** 목소리 파일의 끝에 붙은 빈 소리가 몇 밀리초인지. 파일마다 0.2초에서 2초 넘게까지 달라서 재어 둔다 */
final class Hush {
    static int ms(String path, double sec) {
        MediaExtractor x = new MediaExtractor();
        MediaCodec m = null;
        try {
            x.setDataSource(path);
            MediaFormat f = null;
            for (int i = 0; i < x.getTrackCount() && f == null; i++) if (x.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith("audio/")) { x.selectTrack(i); f = x.getTrackFormat(i); }
            if (f == null) return 0;
            x.seekTo((long) (Math.max(0, sec - 6) * 1e6), MediaExtractor.SEEK_TO_CLOSEST_SYNC);
            m = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            m.configure(f, null, null, 0);
            m.start();
            int ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT), sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), enc = 2;
            Quiet q = new Quiet(sr);
            boolean fed = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long until = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < until) {
                if (!fed) {
                    int i = m.dequeueInputBuffer(5000);
                    if (i >= 0) {
                        int k = x.readSampleData(m.getInputBuffer(i), 0);
                        if (k < 0) { m.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true; }
                        else { m.queueInputBuffer(i, 0, k, x.getSampleTime(), 0); x.advance(); }
                    }
                }
                int o = m.dequeueOutputBuffer(info, 5000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat g = m.getOutputFormat();
                    ch = g.getInteger(MediaFormat.KEY_CHANNEL_COUNT); sr = g.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (g.containsKey("pcm-encoding")) enc = g.getInteger("pcm-encoding");
                    q = new Quiet(sr);
                } else if (o >= 0) {
                    ByteBuffer b = m.getOutputBuffer(o).order(ByteOrder.LITTLE_ENDIAN);
                    b.position(info.offset); b.limit(info.offset + info.size);
                    int size = enc == 4 ? 4 : 2;
                    while (b.remaining() >= size * ch) { double v = 0; for (int i = 0; i < ch; i++) v += enc == 4 ? b.getFloat() : b.getShort() / 32768.0; q.add(v / ch); }
                    m.releaseOutputBuffer(o, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return q.ms();
                }
            }
            return 0;
        } catch (Exception e) { return 0; }
        finally { if (m != null) m.release(); x.release(); }
    }
}
