package cn.dayline.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;

/** Corrects JPEG camera orientation without a dependency or a whole-file copy. */
public final class ImageOrientation {
    private ImageOrientation() {}

    /** The caller retains ownership of both the input and any returned bitmap. */
    public static Bitmap correct(Context context, Uri uri, Bitmap bitmap) {
        if (context == null || uri == null || bitmap == null || bitmap.isRecycled()) return bitmap;
        try {
            int orientation;
            InputStream stream = context.getContentResolver().openInputStream(uri);
            if (stream == null) return bitmap;
            try {
                orientation = JpegExifOrientation.read(stream);
            } finally {
                stream.close();
            }
            if (orientation <= 1 || orientation > 8) return bitmap;
            Matrix transform = new Matrix();
            switch (orientation) {
                case 2: transform.setScale(-1, 1); break;
                case 3: transform.setRotate(180); break;
                case 4: transform.setScale(1, -1); break;
                case 5: transform.setValues(new float[] {0, 1, 0, 1, 0, 0, 0, 0, 1}); break;
                case 6: transform.setRotate(90); break;
                case 7: transform.setValues(new float[] {0, -1, 0, -1, 0, 0, 0, 0, 1}); break;
                case 8: transform.setRotate(270); break;
                default: return bitmap;
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), transform, true);
        } catch (Exception | OutOfMemoryError ignored) {
            // A broken provider, malformed metadata or a tight heap must not lose the background.
            return bitmap;
        }
    }
}

/** Pure Java JPEG/EXIF parser, kept separate so its bounds checks can be unit-tested. */
final class JpegExifOrientation {
    private static final int METADATA_BUDGET = 1024 * 1024;
    private JpegExifOrientation() {}

    static int read(InputStream stream) throws IOException {
        if (stream == null) return 1;
        Reader input = new Reader(stream, METADATA_BUDGET);
        if (input.read() != 0xff || input.read() != 0xd8) return 1;
        while (true) {
            if (input.read() != 0xff) return 1;
            int marker;
            do { marker = input.read(); } while (marker == 0xff);
            // Compressed pixel data begins at SOS; do not inspect it.
            if (marker < 0 || marker == 0 || marker == 0xda || marker == 0xd9) return 1;
            if (marker == 0x01 || (marker >= 0xd0 && marker <= 0xd7)) continue;
            int high = input.read(), low = input.read();
            if (high < 0 || low < 0) return 1;
            int length = (high << 8 | low) - 2;
            if (length < 0) return 1;
            if (marker == 0xe1) {
                byte[] segment = new byte[length];
                if (!input.readFully(segment, 0, length)) return 1;
                int orientation = parseExif(segment);
                if (orientation != 0) return orientation;
            } else if (!input.skipFully(length)) {
                return 1;
            }
        }
    }

    /** Returns zero when this APP1 does not contain a valid orientation. */
    static int parseExif(byte[] bytes) {
        if (bytes == null || bytes.length < 14 || bytes[0] != 'E' || bytes[1] != 'x'
                || bytes[2] != 'i' || bytes[3] != 'f' || bytes[4] != 0 || bytes[5] != 0) return 0;
        final int tiff = 6;
        final boolean little;
        if (bytes[tiff] == 'I' && bytes[tiff + 1] == 'I') little = true;
        else if (bytes[tiff] == 'M' && bytes[tiff + 1] == 'M') little = false;
        else return 0;
        if (u16(bytes, tiff + 2, little) != 42) return 0;
        long relative = u32(bytes, tiff + 4, little);
        long absolute = tiff + relative;
        if (relative < 8 || absolute > bytes.length - 2L) return 0;
        int directory = (int) absolute;
        int entries = u16(bytes, directory, little);
        if (directory + 2L + entries * 12L > bytes.length) return 0;
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + i * 12;
            if (u16(bytes, entry, little) != 0x0112) continue;
            // EXIF orientation is exactly one SHORT, stored inline in the value field.
            if (u16(bytes, entry + 2, little) != 3 || u32(bytes, entry + 4, little) != 1) return 0;
            int orientation = u16(bytes, entry + 8, little);
            return orientation >= 1 && orientation <= 8 ? orientation : 0;
        }
        return 0;
    }

    private static int u16(byte[] bytes, int at, boolean little) {
        int a = bytes[at] & 255, b = bytes[at + 1] & 255;
        return little ? a | b << 8 : a << 8 | b;
    }

    private static long u32(byte[] bytes, int at, boolean little) {
        long a = bytes[at] & 255L, b = bytes[at + 1] & 255L;
        long c = bytes[at + 2] & 255L, d = bytes[at + 3] & 255L;
        return little ? a | b << 8 | c << 16 | d << 24 : a << 24 | b << 16 | c << 8 | d;
    }

    private static final class Reader {
        private final InputStream stream;
        private int remaining;
        private final byte[] discard = new byte[4096];
        Reader(InputStream stream, int budget) { this.stream = stream; remaining = budget; }
        int read() throws IOException {
            if (remaining <= 0) return -1;
            int value = stream.read();
            if (value >= 0) remaining--;
            return value;
        }
        boolean readFully(byte[] buffer, int offset, int length) throws IOException {
            if (length < 0 || length > remaining) return false;
            int end = offset + length;
            while (offset < end) {
                int count = stream.read(buffer, offset, end - offset);
                if (count < 0) return false;
                if (count == 0) {
                    int value = read();
                    if (value < 0) return false;
                    buffer[offset++] = (byte) value;
                } else {
                    remaining -= count;
                    offset += count;
                }
            }
            return true;
        }
        boolean skipFully(int length) throws IOException {
            if (length < 0 || length > remaining) return false;
            while (length > 0) {
                int count = Math.min(length, discard.length);
                if (!readFully(discard, 0, count)) return false;
                length -= count;
            }
            return true;
        }
    }
}
