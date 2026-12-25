package vn.anhsach.app;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.util.SparseIntArray;

import java.io.FileDescriptor;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Làm sạch video bằng cách GHÉP LẠI luồng (remux), KHÔNG mã hóa lại:
 * các khung hình/âm thanh được chép nguyên vẹn sang một tệp MP4 mới,
 * nên chất lượng giữ nguyên còn phần siêu dữ liệu của container
 * (vị trí GPS, thông tin thiết bị, khối udta/meta…) bị bỏ lại.
 * Chỉ giữ hướng xoay để video phát đúng chiều.
 */
public final class VideoCleaner {

    private VideoCleaner() {}

    /** Đọc từ inFd, ghi video sạch ra outFd (MP4). Ném lỗi nếu định dạng không remux được. */
    public static void remux(FileDescriptor inFd, FileDescriptor outFd) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        MediaMuxer mux = null;
        try {
            ex.setDataSource(inFd);
            mux = new MediaMuxer(outFd, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            int trackCount = ex.getTrackCount();
            if (trackCount == 0) throw new IOException("Video không có luồng dữ liệu");

            SparseIntArray indexMap = new SparseIntArray(trackCount);
            int maxInput = 1 << 20; // 1MB tối thiểu
            int rotation = 0;

            for (int i = 0; i < trackCount; i++) {
                MediaFormat fmt = ex.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (!(mime.startsWith("video/") || mime.startsWith("audio/"))) continue; // bỏ phụ đề/metadata
                ex.selectTrack(i);
                int dst = mux.addTrack(fmt);
                indexMap.put(i, dst);
                if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE))
                    maxInput = Math.max(maxInput, fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE));
                if (mime.startsWith("video/") && fmt.containsKey(MediaFormat.KEY_ROTATION))
                    rotation = fmt.getInteger(MediaFormat.KEY_ROTATION);
            }
            if (indexMap.size() == 0) throw new IOException("Không có luồng video/âm thanh hợp lệ");

            if (rotation != 0) mux.setOrientationHint(rotation);
            mux.start();

            ByteBuffer buf = ByteBuffer.allocate(maxInput);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            while (true) {
                int size = ex.readSampleData(buf, 0);
                if (size < 0) break;
                int srcTrack = ex.getSampleTrackIndex();
                int dstTrack = indexMap.get(srcTrack, -1);
                if (dstTrack >= 0) {
                    info.offset = 0;
                    info.size = size;
                    info.presentationTimeUs = ex.getSampleTime();
                    info.flags = (ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                            ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                    mux.writeSampleData(dstTrack, buf, info);
                }
                ex.advance();
            }
            mux.stop();
        } finally {
            try { if (mux != null) mux.release(); } catch (RuntimeException ignored) {}
            ex.release();
        }
    }
}
