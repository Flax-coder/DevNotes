package io.github.flaxcoder.devnotes.services;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

/** Piccole immagini vere per i test, con o senza metadati aggiunti a mano. */
final class TestImages {

    private TestImages() {}

    static byte[] png() { return encode("png", 3, 2); }
    static byte[] jpeg() { return encode("jpg", 3, 2); }

    /** Un WebP strutturalmente valido (VP8X + VP8L con dati finti) con EXIF e XMP. */
    static byte[] webpWithMetadata() {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(ascii("WEBP"));
        chunk(body, "VP8X", new byte[] { 0x0C, 0, 0, 0, 2, 0, 0, 1, 0, 0 });   // flag EXIF+XMP, 3x2
        chunk(body, "VP8L", new byte[] { 0x2F, 2, 0x40, 0, 0 });              // 5 byte: dispari, c'è il riempimento
        chunk(body, "EXIF", ascii("MM GPS segreto"));
        chunk(body, "XMP ", ascii("<x:xmpmeta>casa mia</x:xmpmeta>"));
        byte[] b = body.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(ascii("RIFF"));
        out.writeBytes(le32(b.length));
        out.writeBytes(b);
        return out.toByteArray();
    }

    /** Un JPEG con EXIF (orientamento 6 e un finto dato GPS), XMP, un commento e dati accodati. */
    static byte[] jpegWithMetadata(boolean littleEndian) {
        byte[] jpg = jpeg();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpg, 0, 2);                                                   // SOI
        out.writeBytes(exifSegment(littleEndian));
        out.writeBytes(segment(0xE1, ascii("http://ns.adobe.com/xap/1.0/ <rdf>GPS 45.07,7.68</rdf>")));
        out.writeBytes(segment(0xFE, ascii("Scattata a casa di Mario")));
        out.write(jpg, 2, jpg.length - 2);
        out.writeBytes(ascii("PK dati nascosti dopo la fine"));
        return out.toByteArray();
    }

    /** Un PNG con chunk di testo, eXIf e tIME prima di IDAT e dati accodati dopo IEND. */
    static byte[] pngWithMetadata() {
        byte[] png = png();
        int afterIhdr = 8 + 12 + 13;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(png, 0, afterIhdr);
        out.writeBytes(pngChunk("tEXt", ascii("Comment" + (char) 0 + "GPS 45.07,7.68")));
        out.writeBytes(pngChunk("eXIf", ascii("MM GPS segreto")));
        out.writeBytes(pngChunk("tIME", new byte[] { 0x07, (byte) 0xEA, 12, 4, 10, 0, 0 }));
        out.write(png, afterIhdr, png.length - afterIhdr);
        out.writeBytes(ascii("dati nascosti"));
        return out.toByteArray();
    }

    static String ascii(byte[] b) { return new String(b, StandardCharsets.ISO_8859_1); }

    // -----------------------------------------------------------------

    private static byte[] encode(String format, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) img.setRGB(x, y, new Color(40 * x, 90 * y, 200).getRGB());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(img, format, out)) throw new IllegalStateException(format);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static byte[] exifSegment(boolean le) {
        ByteArrayOutputStream t = new ByteArrayOutputStream();
        t.writeBytes(le ? ascii("II") : ascii("MM"));
        t.writeBytes(u16(42, le));
        t.writeBytes(u32(8, le));
        t.writeBytes(u16(2, le));                                     // due voci
        t.writeBytes(u16(0x010F, le)); t.writeBytes(u16(2, le));      // Make, ASCII
        t.writeBytes(u32(4, le)); t.writeBytes(ascii("GPS" + (char) 0));
        t.writeBytes(u16(0x0112, le)); t.writeBytes(u16(3, le));      // Orientation, SHORT
        t.writeBytes(u32(1, le)); t.writeBytes(u16(6, le)); t.writeBytes(u16(0, le));
        t.writeBytes(u32(0, le));
        ByteArrayOutputStream d = new ByteArrayOutputStream();
        d.writeBytes(new byte[] { 'E', 'x', 'i', 'f', 0, 0 });
        d.writeBytes(t.toByteArray());
        return segment(0xE1, d.toByteArray());
    }

    private static byte[] segment(int marker, byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0xFF);
        out.write(marker);
        out.writeBytes(u16(data.length + 2, false));
        out.writeBytes(data);
        return out.toByteArray();
    }

    private static byte[] pngChunk(String type, byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(u32(data.length, false));
        out.writeBytes(ascii(type));
        out.writeBytes(data);
        CRC32 crc = new CRC32();
        crc.update(ascii(type));
        crc.update(data);
        out.writeBytes(u32((int) crc.getValue(), false));
        return out.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) {
        out.writeBytes(ascii(type));
        out.writeBytes(le32(data.length));
        out.writeBytes(data);
        if (data.length % 2 == 1) out.write(0);
    }

    private static byte[] ascii(String s) { return s.getBytes(StandardCharsets.ISO_8859_1); }
    private static byte[] le32(int v) { return u32(v, true); }
    private static byte[] u16(int v, boolean le) {
        return le ? new byte[] { (byte) v, (byte) (v >>> 8) } : new byte[] { (byte) (v >>> 8), (byte) v };
    }
    private static byte[] u32(int v, boolean le) {
        return le ? new byte[] { (byte) v, (byte) (v >>> 8), (byte) (v >>> 16), (byte) (v >>> 24) }
                  : new byte[] { (byte) (v >>> 24), (byte) (v >>> 16), (byte) (v >>> 8), (byte) v };
    }
}
