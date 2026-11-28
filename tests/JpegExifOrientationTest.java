package cn.dayline.app;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Random;

public final class JpegExifOrientationTest {
    private static int checks;
    private static void check(boolean ok, String message) {
        checks++; if (!ok) throw new AssertionError(message);
    }
    private static void put16(byte[] b, int at, int value, boolean little) {
        b[at] = (byte) (little ? value : value >>> 8);
        b[at + 1] = (byte) (little ? value >>> 8 : value);
    }
    private static void put32(byte[] b, int at, int value, boolean little) {
        for (int i = 0; i < 4; i++) b[at + i] = (byte) (value >>> (little ? i * 8 : (3 - i) * 8));
    }
    private static byte[] exif(int orientation, boolean little) {
        byte[] b = new byte[32];
        b[0] = 'E'; b[1] = 'x'; b[2] = 'i'; b[3] = 'f';
        b[6] = b[7] = (byte) (little ? 'I' : 'M');
        put16(b, 8, 42, little); put32(b, 10, 8, little); put16(b, 14, 1, little);
        put16(b, 16, 0x112, little); put16(b, 18, 3, little);
        put32(b, 20, 1, little); put16(b, 24, orientation, little);
        return b;
    }
    private static byte[] jpeg(byte[] exif) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(255); b.write(216);
        b.write(255); b.write(224); b.write(0); b.write(6); b.write(new byte[] {1,2,3,4});
        b.write(255); b.write(225); b.write((exif.length + 2) >>> 8); b.write(exif.length + 2);
        b.write(exif); b.write(255); b.write(218);
        return b.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        for (boolean little : new boolean[] {true, false}) {
            for (int orientation = 1; orientation <= 8; orientation++) {
                byte[] exif = exif(orientation, little);
                check(JpegExifOrientation.parseExif(exif) == orientation, "parse all orientations and byte orders");
                check(JpegExifOrientation.read(new ByteArrayInputStream(jpeg(exif))) == orientation, "read JPEG APP1");
            }
            for (int invalid : new int[] {0, 9, 65535}) {
                check(JpegExifOrientation.parseExif(exif(invalid, little)) == 0, "invalid orientation");
            }
            byte[] bad = exif(6, little); put32(bad, 10, -1, little);
            check(JpegExifOrientation.parseExif(bad) == 0, "unsigned directory bounds");
            bad = exif(6, little); put16(bad, 14, 65535, little);
            check(JpegExifOrientation.parseExif(bad) == 0, "directory count bounds");
            bad = exif(6, little); put32(bad, 20, 2, little);
            check(JpegExifOrientation.parseExif(bad) == 0, "SHORT value count");
            bad = exif(6, little); put16(bad, 18, 4, little);
            check(JpegExifOrientation.parseExif(bad) == 0, "wrong value type");
        }
        byte[] good = jpeg(exif(8, true));
        for (int end = 0; end < good.length; end++) {
            byte[] truncated = new byte[end]; System.arraycopy(good, 0, truncated, 0, end);
            int orientation = JpegExifOrientation.read(new ByteArrayInputStream(truncated));
            check(orientation >= 1 && orientation <= 8, "truncated data must not crash");
        }
        Random random = new Random(31129);
        for (int i = 0; i < 20000; i++) {
            byte[] mutated = exif(6, (i & 1) == 0);
            for (int n = 0; n < 5; n++) mutated[random.nextInt(mutated.length)] = (byte) random.nextInt(256);
            int result = JpegExifOrientation.parseExif(mutated);
            check(result >= 0 && result <= 8, "malformed APP1 bounds");
            byte[] junk = new byte[random.nextInt(180)]; random.nextBytes(junk);
            result = JpegExifOrientation.read(new ByteArrayInputStream(junk));
            check(result >= 1 && result <= 8, "malformed JPEG bounds");
        }
        final int[] read = {0};
        InputStream endlessFill = new InputStream() {
            @Override public int read() {
                int position = read[0]++; return position == 1 ? 0xd8 : 0xff;
            }
        };
        check(JpegExifOrientation.read(endlessFill) == 1, "budget exhaustion returns original orientation");
        check(read[0] <= 1024 * 1024, "metadata read capped at one MiB");
        check(JpegExifOrientation.read(null) == 1, "null stream");
        System.out.println("PASS: " + checks + " JPEG orientation checks");
    }
}
