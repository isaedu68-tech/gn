package vn.anhsach.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Xóa siêu dữ liệu ở mức byte, không nén lại nên điểm ảnh giữ nguyên.
 * Chỉ giữ những khối cần để hiển thị đúng (danh sách cho phép), mọi khối khác đều bỏ.
 */
public final class ImageCleaner {

    public static final class Result {
        public byte[] data;
        public String mime;
        public String ext;
        public final Set<String> found = new LinkedHashSet<>();
        int orientation = 1;
    }

    private static final String[] AI_KEYS = {
            "c2pa", "trainedalgorithmicmedia", "stable diffusion", "negative prompt", "midjourney",
            "dall-e", "dall·e", "openai", "gpt-4o", "firefly", "comfyui", "\"class_type\"", "novelai",
            "generative", "made with google ai", "sd-metadata", "invokeai", "cfg scale"};
    private static final String[] EDITOR_KEYS = {
            "photoshop", "lightroom", "snapseed", "picsart", "canva", "gimp", "capcut", "meitu",
            "facetune", "remini", "pixlr", "xmpmm:history", "photoroom", "vsco"};
    private static final Set<String> PNG_KEEP = new HashSet<>(Arrays.asList(
            "IHDR", "PLTE", "IDAT", "IEND", "tRNS", "gAMA", "cHRM", "sRGB", "iCCP", "sBIT", "bKGD",
            "pHYs", "cICP", "mDCV", "cLLI", "acTL", "fcTL", "fdAT"));
    private static final Set<String> WEBP_KEEP = new HashSet<>(Arrays.asList(
            "VP8 ", "VP8L", "VP8X", "ALPH", "ANIM", "ANMF", "ICCP"));
    private static final byte[] PNG_SIG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    private ImageCleaner() {}

    /** Trả về null nếu định dạng cần giải mã lại (HEIC, AVIF...). */
    public static Result clean(byte[] in) throws IOException {
        try {
            if (in.length > 3 && u8(in, 0) == 0xFF && u8(in, 1) == 0xD8) return jpeg(in);
            if (in.length > 8 && Arrays.equals(Arrays.copyOf(in, 8), PNG_SIG)) return png(in);
            if (in.length > 12 && ascii(in, 0, 4).equals("RIFF") && ascii(in, 8, 4).equals("WEBP")) return webp(in);
            return null;
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            throw new IOException("Tệp ảnh bị hỏng", e);
        }
    }

    // ---------------------------------------------------------------- JPEG
    private static Result jpeg(byte[] in) throws IOException {
        Result r = new Result();
        r.mime = "image/jpeg";
        r.ext = "jpg";
        ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
        ByteArrayOutputStream jfif = new ByteArrayOutputStream();
        boolean sawScan = false, ended = false;
        int p = 2;
        while (p + 1 < in.length) {
            if (u8(in, p) != 0xFF) throw new IOException("Sai cấu trúc JPEG");
            int m = u8(in, p + 1);
            if (m == 0xFF) { p++; continue; }
            if (m == 0xD9) { p += 2; ended = true; break; }
            if (m == 0x01 || (m >= 0xD0 && m <= 0xD7)) { p += 2; continue; }
            int len = be16(in, p + 2);
            int end = p + 2 + len;
            if (len < 2 || end > in.length) throw new IOException("Đoạn JPEG sai độ dài");
            int d = p + 4, n = len - 2;
            boolean app = m >= 0xE0 && m <= 0xEF;
            if (app || m == 0xFE) {
                if (m == 0xE0 && starts(in, d, n, "JFIF\0") && n >= 14) {
                    // giữ JFIF nhưng bỏ ảnh thu nhỏ nhúng bên trong
                    byte[] h = Arrays.copyOfRange(in, d, d + 14);
                    h[12] = 0;
                    h[13] = 0;
                    segment(jfif, 0xE0, h);
                } else if ((m == 0xE2 && starts(in, d, n, "ICC_PROFILE\0"))
                        || (m == 0xEE && starts(in, d, n, "Adobe"))) {
                    body.write(in, p, end - p);
                } else {
                    byte[] seg = Arrays.copyOfRange(in, d, end);
                    if (m == 0xE1 && starts(in, d, n, "Exif\0")) {
                        exif(Arrays.copyOfRange(seg, Math.min(6, seg.length), seg.length), r);
                    } else if (m == 0xE1) r.found.add("XMP / lịch sử chỉnh sửa");
                    else if (m == 0xED) r.found.add("IPTC / dữ liệu Photoshop");
                    else if (m == 0xEB) r.found.add("Khối JUMBF / C2PA");
                    else if (m == 0xFE) r.found.add("Ghi chú trong tệp");
                    else r.found.add("Dữ liệu riêng của ứng dụng");
                    keywords(seg, r);
                }
                p = end;
                continue;
            }
            body.write(in, p, end - p);
            p = end;
            if (m == 0xDA) {
                sawScan = true;
                int s = p;
                while (p < in.length) {
                    if (u8(in, p) == 0xFF && p + 1 < in.length) {
                        int k = u8(in, p + 1);
                        if (k != 0 && k != 0xFF && !(k >= 0xD0 && k <= 0xD7)) break;
                    }
                    p++;
                }
                body.write(in, s, p - s);
            }
        }
        if (!sawScan) throw new IOException("JPEG không có dữ liệu ảnh");
        if (ended && p < in.length) {
            r.found.add("Dữ liệu đính sau ảnh");
            keywords(Arrays.copyOfRange(in, p, in.length), r);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(0xFF);
        out.write(0xD8);
        jfif.writeTo(out);
        if (r.orientation != 1) {
            byte[] t = orientationTiff(r.orientation);
            byte[] e = new byte[6 + t.length];
            System.arraycopy(new byte[]{'E', 'x', 'i', 'f', 0, 0}, 0, e, 0, 6);
            System.arraycopy(t, 0, e, 6, t.length);
            segment(out, 0xE1, e);
        }
        body.writeTo(out);
        out.write(0xFF);
        out.write(0xD9);
        r.data = out.toByteArray();
        return r;
    }

    private static void segment(ByteArrayOutputStream o, int marker, byte[] d) {
        int len = d.length + 2;
        o.write(0xFF);
        o.write(marker);
        o.write(len >> 8);
        o.write(len);
        o.write(d, 0, d.length);
    }

    // ---------------------------------------------------------------- PNG
    private static Result png(byte[] in) throws IOException {
        Result r = new Result();
        r.mime = "image/png";
        r.ext = "png";
        ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
        int p = 8, ihdrEnd = 0;
        boolean ended = false;
        while (p + 12 <= in.length) {
            long n = be32(in, p);
            if (p + 12 + n > in.length) throw new IOException("Khối PNG sai độ dài");
            String type = ascii(in, p + 4, 4);
            int end = (int) (p + 12 + n);
            if (PNG_KEEP.contains(type)) {
                body.write(in, p, end - p);
                if (type.equals("IHDR")) ihdrEnd = body.size();
            } else {
                byte[] c = Arrays.copyOfRange(in, p + 8, end - 4);
                if (type.equals("eXIf")) exif(c, r);
                else if (type.endsWith("Xt")) {
                    int z = 0;
                    while (z < c.length && c[z] != 0) z++;
                    String key = ascii(c, 0, z);
                    if (key.matches("(?i)parameters|prompt|workflow|dream|sd-metadata|generation_data|invokeai.*"))
                        r.found.add("Prompt / thông số AI");
                    else if (key.startsWith("XML:com.adobe.xmp")) r.found.add("XMP / lịch sử chỉnh sửa");
                    else r.found.add("Ghi chú trong tệp");
                } else if (type.equals("caBX")) r.found.add("Khối JUMBF / C2PA");
                else if (type.equals("tIME")) r.found.add("Thời điểm chỉnh sửa");
                else r.found.add("Dữ liệu riêng của ứng dụng");
                keywords(c, r);
            }
            p = end;
            if (type.equals("IEND")) { ended = true; break; }
        }
        if (!ended || ihdrEnd == 0) throw new IOException("PNG không trọn vẹn");
        if (p < in.length) r.found.add("Dữ liệu đính sau ảnh");
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(PNG_SIG, 0, 8);
        byte[] b = body.toByteArray();
        out.write(b, 0, ihdrEnd);
        if (r.orientation != 1) {
            byte[] t = orientationTiff(r.orientation);
            byte[] c = new byte[4 + t.length];
            System.arraycopy(new byte[]{'e', 'X', 'I', 'f'}, 0, c, 0, 4);
            System.arraycopy(t, 0, c, 4, t.length);
            CRC32 crc = new CRC32();
            crc.update(c);
            writeBe32(out, t.length);
            out.write(c, 0, c.length);
            writeBe32(out, crc.getValue());
        }
        out.write(b, ihdrEnd, b.length - ihdrEnd);
        r.data = out.toByteArray();
        return r;
    }

    // ---------------------------------------------------------------- WebP
    private static Result webp(byte[] in) throws IOException {
        Result r = new Result();
        r.mime = "image/webp";
        r.ext = "webp";
        ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
        long limit = Math.min(in.length, le32(in, 4) + 8);
        int p = 12, flagsAt = -1;
        while (p + 8 <= limit) {
            String type = ascii(in, p, 4);
            long n = le32(in, p + 4);
            if (p + 8 + n > in.length) throw new IOException("Khối WebP sai độ dài");
            int dataEnd = (int) (p + 8 + n);
            if (WEBP_KEEP.contains(type)) {
                if (type.equals("VP8X")) flagsAt = body.size() + 8;
                body.write(in, p, dataEnd - p);
                if ((n & 1) == 1) body.write(0);
            } else {
                byte[] c = Arrays.copyOfRange(in, p + 8, dataEnd);
                if (type.equals("EXIF")) {
                    boolean pre = c.length > 6 && ascii(c, 0, 4).equals("Exif");
                    exif(pre ? Arrays.copyOfRange(c, 6, c.length) : c, r);
                } else if (type.equals("XMP ")) r.found.add("XMP / lịch sử chỉnh sửa");
                else if (type.equals("C2PA")) r.found.add("Khối JUMBF / C2PA");
                else r.found.add("Dữ liệu riêng của ứng dụng");
                keywords(c, r);
            }
            p = (int) (dataEnd + (n & 1));
        }
        if (limit < in.length) r.found.add("Dữ liệu đính sau ảnh");
        byte[] b = body.toByteArray();
        if (b.length == 0) throw new IOException("WebP không có dữ liệu ảnh");
        byte[] t = r.orientation != 1 && flagsAt >= 0 ? orientationTiff(r.orientation) : null;
        if (flagsAt >= 0) b[flagsAt] = (byte) ((b[flagsAt] & ~0x0C) | (t != null ? 0x08 : 0));
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(new byte[]{'R', 'I', 'F', 'F'}, 0, 4);
        writeLe32(out, 4 + b.length + (t == null ? 0 : 8 + t.length));
        out.write(new byte[]{'W', 'E', 'B', 'P'}, 0, 4);
        out.write(b, 0, b.length);
        if (t != null) {
            out.write(new byte[]{'E', 'X', 'I', 'F'}, 0, 4);
            writeLe32(out, t.length);
            out.write(t, 0, t.length);
        }
        r.data = out.toByteArray();
        return r;
    }

    // ---------------------------------------------------------------- EXIF
    /** Đọc hướng xoay và ghi nhận loại thông tin có trong EXIF. */
    private static void exif(byte[] t, Result r) {
        r.found.add("EXIF");
        try {
            boolean le = t[0] == 'I';
            int ifd = (int) e32(t, 4, le);
            int n = e16(t, ifd, le);
            for (int i = 0; i < n; i++) {
                int e = ifd + 2 + i * 12;
                switch (e16(t, e, le)) {
                    case 0x0112:
                        int o = e16(t, e + 8, le);
                        if (o >= 1 && o <= 8) r.orientation = o;
                        break;
                    case 0x8825: r.found.add("Vị trí GPS"); break;
                    case 0x0131: r.found.add("Tên phần mềm chỉnh sửa"); break;
                    case 0x010F:
                    case 0x0110: r.found.add("Tên máy chụp"); break;
                    default: break;
                }
            }
        } catch (IndexOutOfBoundsException ignored) {
            // EXIF hỏng: vẫn bị xóa, chỉ không đọc được chi tiết
        }
    }

    private static byte[] orientationTiff(int o) {
        return new byte[]{'I', 'I', 42, 0, 8, 0, 0, 0, 1, 0, 0x12, 0x01, 3, 0, 1, 0, 0, 0,
                (byte) o, 0, 0, 0, 0, 0, 0, 0};
    }

    private static void keywords(byte[] c, Result r) {
        String s = new String(c, 0, Math.min(c.length, 1 << 20), StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        for (String k : AI_KEYS) if (s.contains(k)) { r.found.add("Dấu vết xử lý AI"); break; }
        for (String k : EDITOR_KEYS) if (s.contains(k)) { r.found.add("Dấu vết app chỉnh ảnh"); break; }
    }

    // ---------------------------------------------------------------- tiện ích
    private static int u8(byte[] b, int i) { return b[i] & 0xFF; }
    private static int be16(byte[] b, int i) { return u8(b, i) << 8 | u8(b, i + 1); }
    private static long be32(byte[] b, int i) { return (long) be16(b, i) << 16 | be16(b, i + 2); }
    private static int le16(byte[] b, int i) { return u8(b, i) | u8(b, i + 1) << 8; }
    private static long le32(byte[] b, int i) { return le16(b, i) | (long) le16(b, i + 2) << 16; }
    private static int e16(byte[] b, int i, boolean le) { return le ? le16(b, i) : be16(b, i); }
    private static long e32(byte[] b, int i, boolean le) { return le ? le32(b, i) : be32(b, i); }
    private static String ascii(byte[] b, int i, int n) { return new String(b, i, n, StandardCharsets.ISO_8859_1); }
    private static boolean starts(byte[] b, int i, int n, String s) {
        return n >= s.length() && ascii(b, i, s.length()).equals(s);
    }
    private static void writeBe32(ByteArrayOutputStream o, long v) {
        for (int s = 24; s >= 0; s -= 8) o.write((int) (v >> s));
    }
    private static void writeLe32(ByteArrayOutputStream o, long v) {
        for (int s = 0; s <= 24; s += 8) o.write((int) (v >> s));
    }
}
