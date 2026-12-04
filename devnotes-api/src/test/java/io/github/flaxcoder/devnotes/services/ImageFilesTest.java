package io.github.flaxcoder.devnotes.services;

import static io.github.flaxcoder.devnotes.services.TestImages.ascii;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.flaxcoder.devnotes.services.ImageFiles.Format;

class ImageFilesTest {

    private static BufferedImage decode(byte[] b) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(b));
    }

    private static void assertSamePixels(BufferedImage a, BufferedImage b) {
        assertEquals(a.getWidth(), b.getWidth());
        assertEquals(a.getHeight(), b.getHeight());
        for (int x = 0; x < a.getWidth(); x++)
            for (int y = 0; y < a.getHeight(); y++) assertEquals(a.getRGB(x, y), b.getRGB(x, y));
    }

    @Test
    void riconosceIlFormatoDaiByte() {
        assertEquals(Format.JPEG, ImageFiles.detect(TestImages.jpeg()));
        assertEquals(Format.PNG, ImageFiles.detect(TestImages.png()));
        assertEquals(Format.WEBP, ImageFiles.detect(TestImages.webpWithMetadata()));
        assertNull(ImageFiles.detect("<svg onload=alert(1)>".getBytes()));
        assertNull(ImageFiles.detect(new byte[0]));
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void jpegPerdeEXIFXmpCommentiEDatiAccodatiMaTieneLOrientamento(boolean littleEndian) throws IOException {
        byte[] dirty = TestImages.jpegWithMetadata(littleEndian);

        byte[] clean = ImageFiles.stripMetadata(dirty, Format.JPEG);

        String s = ascii(clean);
        assertFalse(s.contains("GPS"), s);
        assertFalse(s.contains("Mario"));
        assertFalse(s.contains("nascosti"));
        assertTrue(s.endsWith(ascii(new byte[] { (byte) 0xFF, (byte) 0xD9 })));
        // al posto dell'EXIF originale c'è quello minimo con solo l'orientamento 6
        assertTrue(s.contains(ascii(ImageFiles.orientationOnlyExif(6))));
        assertSamePixels(decode(TestImages.jpeg()), decode(clean));
    }

    @Test
    void jpegSenzaMetadatiRestaIdentico() {
        byte[] jpg = TestImages.jpeg();
        assertArrayEquals(jpg, ImageFiles.stripMetadata(jpg, Format.JPEG));
    }

    @Test
    void pngPerdeTestiEXIFDataEDatiAccodati() throws IOException {
        byte[] clean = ImageFiles.stripMetadata(TestImages.pngWithMetadata(), Format.PNG);

        String s = ascii(clean);
        for (String gone : new String[] { "tEXt", "eXIf", "tIME", "GPS", "nascosti" }) assertFalse(s.contains(gone), gone);
        assertArrayEquals(TestImages.png(), clean);
        assertSamePixels(decode(TestImages.png()), decode(clean));
    }

    @Test
    void webpPerdeEXIFEXmpEAggiornaIntestazioni() {
        byte[] clean = ImageFiles.stripMetadata(TestImages.webpWithMetadata(), Format.WEBP);

        String s = ascii(clean);
        assertFalse(s.contains("EXIF"));
        assertFalse(s.contains("XMP"));
        assertFalse(s.contains("GPS"));
        assertTrue(s.contains("VP8L"));
        // dimensione RIFF = tutto tranne i primi 8 byte; flag EXIF/XMP spenti
        int riff = (clean[4] & 0xFF) | (clean[5] & 0xFF) << 8 | (clean[6] & 0xFF) << 16 | (clean[7] & 0xFF) << 24;
        assertEquals(clean.length - 8, riff);
        assertEquals(0, clean[20] & 0x0C);
        assertEquals(12 + 18 + 14, clean.length);   // header + VP8X + VP8L (5 byte + riempimento)
    }

    @Test
    void fileTroncatiORovinatiRifiutati() {
        byte[] jpg = TestImages.jpeg();
        byte[] png = TestImages.png();
        assertThrows(IllegalArgumentException.class, () -> ImageFiles.stripMetadata(Arrays.copyOf(jpg, jpg.length / 2), Format.JPEG));
        assertThrows(IllegalArgumentException.class, () -> ImageFiles.stripMetadata(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF }, Format.JPEG));
        assertThrows(IllegalArgumentException.class, () -> ImageFiles.stripMetadata(Arrays.copyOf(png, png.length - 5), Format.PNG));
        byte[] webp = TestImages.webpWithMetadata();
        webp[4] = (byte) 0xFF;   // dimensione RIFF più grande del file
        assertThrows(IllegalArgumentException.class, () -> ImageFiles.stripMetadata(webp, Format.WEBP));
    }
}
