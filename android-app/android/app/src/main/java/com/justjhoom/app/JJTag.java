package com.justjhoom.app;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Rewrites the ID3v2 tag at the start of an MP3: sets the song name (TIT2), singer (TPE1) and,
 * when given, the cover (APIC), and keeps every other frame that was already there.
 */
final class JJTag {

    private JJTag() {}

    private static int syncsafe(byte[] b, int i) {
        return ((b[i] & 0x7f) << 21) | ((b[i + 1] & 0x7f) << 14) | ((b[i + 2] & 0x7f) << 7) | (b[i + 3] & 0x7f);
    }

    private static int be32(byte[] b, int i) {
        return ((b[i] & 0xff) << 24) | ((b[i + 1] & 0xff) << 16) | ((b[i + 2] & 0xff) << 8) | (b[i + 3] & 0xff);
    }

    private static void putSize(ByteArrayOutputStream o, int n, boolean safe) {
        if (safe) {
            o.write((n >> 21) & 0x7f);
            o.write((n >> 14) & 0x7f);
            o.write((n >> 7) & 0x7f);
            o.write(n & 0x7f);
        } else {
            o.write((n >> 24) & 0xff);
            o.write((n >> 16) & 0xff);
            o.write((n >> 8) & 0xff);
            o.write(n & 0xff);
        }
    }

    private static void frame(ByteArrayOutputStream o, String id, byte[] data, boolean v4) {
        o.write(id.getBytes(StandardCharsets.ISO_8859_1), 0, 4);
        putSize(o, data.length, v4);
        o.write(0);
        o.write(0);
        o.write(data, 0, data.length);
    }

    private static byte[] text(String s) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(1); // UTF-16 with byte order mark, valid in ID3v2.3 and 2.4
        o.write(0xff);
        o.write(0xfe);
        byte[] t = s.getBytes(StandardCharsets.UTF_16LE);
        o.write(t, 0, t.length);
        return o.toByteArray();
    }

    private static byte[] picture(byte[] jpeg) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(0);
        byte[] m = "image/jpeg".getBytes(StandardCharsets.ISO_8859_1);
        o.write(m, 0, m.length);
        o.write(0);
        o.write(3); // front cover
        o.write(0); // empty description
        o.write(jpeg, 0, jpeg.length);
        return o.toByteArray();
    }

    /** Bytes taken by the ID3v2 tag at the start of the file (0 when there is none). */
    static int tagLength(byte[] file) {
        if (file.length > 10 && file[0] == 'I' && file[1] == 'D' && file[2] == '3') {
            int n = 10 + syncsafe(file, 6) + (((file[3] & 0xff) == 4 && (file[5] & 0x10) != 0) ? 10 : 0);
            return Math.min(n, file.length);
        }
        return 0;
    }

    static byte[] write(byte[] file, String title, String artist, byte[] coverJpeg) throws Exception {
        int audioStart = 0;
        int ver = 3;
        ByteArrayOutputStream kept = new ByteArrayOutputStream();
        if (file.length > 10 && file[0] == 'I' && file[1] == 'D' && file[2] == '3') {
            int v = file[3] & 0xff;
            int flags = file[5] & 0xff;
            int size = syncsafe(file, 6);
            audioStart = 10 + size + ((v == 4 && (flags & 0x10) != 0) ? 10 : 0);
            if (audioStart > file.length) throw new Exception("damaged tag");
            boolean readable = (v == 3 || v == 4) && (flags & 0x80) == 0;
            if (readable) {
                ver = v;
                int p = 10;
                if ((flags & 0x40) != 0) p += v == 4 ? syncsafe(file, 10) : be32(file, 10) + 4;
                int end = 10 + size;
                while (p + 10 <= end) {
                    if (file[p] == 0) break;
                    String id = new String(file, p, 4, StandardCharsets.ISO_8859_1);
                    int fs = v == 4 ? syncsafe(file, p + 4) : be32(file, p + 4);
                    if (fs < 0 || p + 10 + fs > end || !id.matches("[A-Z0-9]{4}")) break;
                    boolean replace = id.equals("TIT2") || id.equals("TPE1") || (coverJpeg != null && id.equals("APIC"));
                    if (!replace) kept.write(file, p, 10 + fs);
                    p += 10 + fs;
                }
            }
        }
        boolean v4 = ver == 4;
        ByteArrayOutputStream frames = new ByteArrayOutputStream();
        if (title != null && !title.isEmpty()) frame(frames, "TIT2", text(title), v4);
        if (artist != null && !artist.isEmpty()) frame(frames, "TPE1", text(artist), v4);
        if (coverJpeg != null) frame(frames, "APIC", picture(coverJpeg), v4);
        byte[] k = kept.toByteArray();
        frames.write(k, 0, k.length);
        int padding = 2048;
        int body = frames.size() + padding;

        ByteArrayOutputStream out = new ByteArrayOutputStream(file.length + body + 64);
        out.write('I');
        out.write('D');
        out.write('3');
        out.write(ver);
        out.write(0);
        out.write(0);
        putSize(out, body, true);
        byte[] f = frames.toByteArray();
        out.write(f, 0, f.length);
        out.write(new byte[padding], 0, padding);
        if (file.length - audioStart <= 0) throw new Exception("no audio after the tag");
        out.write(file, audioStart, file.length - audioStart);
        return out.toByteArray();
    }
}
