package io.github.flaxcoder.devnotes.services;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Controlli e pulizia delle immagini caricate (articoli e foto profilo).
 *
 * <ul>
 *   <li>Il formato si decide dai primi byte del file, non dal Content-Type dichiarato dal client
 *       (facile da falsificare). Solo JPEG, PNG e WebP: niente SVG, che può contenere script.</li>
 *   <li>Si tolgono i metadati: EXIF (posizione GPS, modello del telefono, data e ora dello scatto),
 *       XMP, commenti, testi PNG e qualsiasi byte accodato dopo la fine dell'immagine.
 *       L'immagine non viene ricodificata: i pixel restano identici, nessuna perdita di qualità.
 *       Del JPEG si conserva solo l'orientamento, altrimenti le foto fatte col telefono
 *       comparirebbero ruotate.</li>
 * </ul>
 * Un file con la struttura rovinata viene rifiutato ({@link IllegalArgumentException}).
 */
public final class ImageFiles {

    private ImageFiles() {}

    public enum Format {
        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        WEBP("image/webp", "webp");

        public final String contentType;
        public final String extension;

        Format(String contentType, String extension) {
            this.contentType = contentType;
            this.extension = extension;
        }
    }

    /** Il formato riconosciuto dai primi byte, oppure null se non è un formato ammesso. */
    public static Format detect(byte[] b) {
        if (startsWith(b, 0, 0xFF, 0xD8, 0xFF)) return Format.JPEG;
        if (startsWith(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return Format.PNG;
        if (startsWith(b, 0, 'R', 'I', 'F', 'F') && startsWith(b, 8, 'W', 'E', 'B', 'P')) return Format.WEBP;
        return null;
    }

    /** Una copia dell'immagine senza metadati. */
    public static byte[] stripMetadata(byte[] b, Format format) {
        try {
            return switch (format) {
                case JPEG -> stripJpeg(b);
                case PNG -> stripPng(b);
                case WEBP -> stripWebp(b);
            };
        } catch (IndexOutOfBoundsException e) {
            throw new IllegalArgumentException("Immagine danneggiata", e);
        }
    }

    // ---------------------------------------------------------------- JPEG

    private static final byte[] EXIF_ID = { 'E', 'x', 'i', 'f', 0, 0 };
    private static final byte[] ICC_ID = "ICC_PROFILE".getBytes(StandardCharsets.US_ASCII);

    private static byte[] stripJpeg(byte[] b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(b.length);
        out.write(0xFF);
        out.write(0xD8);
        int pos = 2;

        while (true) {
            if ((b[pos] & 0xFF) != 0xFF) throw new IllegalArgumentException("JPEG danneggiato");
            while ((b[pos] & 0xFF) == 0xFF) pos++;          // byte di riempimento
            int marker = b[pos++] & 0xFF;

            if (marker == 0xD9) {                            // EOI: fine immagine, il resto si scarta
                out.write(0xFF);
                out.write(0xD9);
                return out.toByteArray();
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {   // marker senza lunghezza
                out.write(0xFF);
                out.write(marker);
                continue;
            }

            int len = ((b[pos] & 0xFF) << 8) | (b[pos + 1] & 0xFF);
            if (len < 2 || pos + len > b.length) throw new IllegalArgumentException("JPEG danneggiato");
            int dataStart = pos + 2;
            int end = pos + len;

            if (keepJpegSegment(marker, b, dataStart, end)) {
                out.write(0xFF);
                out.write(marker);
                out.write(b, pos, len);
            } else if (marker == 0xE1 && startsWith(b, dataStart, EXIF_ID)) {
                int orientation = exifOrientation(b, dataStart + EXIF_ID.length, end);
                if (orientation >= 2 && orientation <= 8) out.writeBytes(orientationOnlyExif(orientation));
            }
            pos = end;

            if (marker == 0xDA) {                            // SOS: segue il dato compresso
                int scanEnd = scanEnd(b, pos);
                out.write(b, pos, scanEnd - pos);
                pos = scanEnd;
            }
        }
    }

    /**
     * Si tengono i segmenti che servono a disegnare l'immagine e a renderne bene i colori
     * (tabelle, frame, scansioni, JFIF, profilo colore ICC, Adobe). Tutto il resto no:
     * EXIF/XMP (APP1), Photoshop/IPTC (APP13), commenti (COM), anteprime incorporate (MPF in APP2).
     */
    private static boolean keepJpegSegment(int marker, byte[] b, int dataStart, int end) {
        if (marker == 0xFE) return false;                                   // COM
        if (marker >= 0xE0 && marker <= 0xEF) {                             // APPn
            if (marker == 0xE0 || marker == 0xEE) return true;              // JFIF, Adobe
            return marker == 0xE2 && end - dataStart > ICC_ID.length && startsWith(b, dataStart, ICC_ID);
        }
        return true;
    }

    /** Dove finisce il dato compresso: al primo marker vero (non 0xFF00 né un restart RSTn). */
    private static int scanEnd(byte[] b, int pos) {
        while (true) {
            if ((b[pos] & 0xFF) == 0xFF) {
                int next = b[pos + 1] & 0xFF;
                if (next != 0x00 && !(next >= 0xD0 && next <= 0xD7) && next != 0xFF) return pos;
            }
            pos++;
        }
    }

    /** Il valore del tag Orientation (0x0112) nella prima IFD dell'EXIF, 0 se manca. */
    private static int exifOrientation(byte[] b, int tiff, int end) {
        if (end - tiff < 8) return 0;
        boolean little = b[tiff] == 'I' && b[tiff + 1] == 'I';
        if (!little && !(b[tiff] == 'M' && b[tiff + 1] == 'M')) return 0;
        long ifd = tiff + u32(b, tiff + 4, little);
        if (ifd + 2 > end) return 0;
        int count = u16(b, (int) ifd, little);
        for (int i = 0; i < count; i++) {
            int entry = (int) ifd + 2 + i * 12;
            if (entry + 12 > end) return 0;
            if (u16(b, entry, little) == 0x0112) return u16(b, entry + 8, little);
        }
        return 0;
    }

    /** Un segmento EXIF minimo che contiene solo l'orientamento. */
    static byte[] orientationOnlyExif(int orientation) {
        byte[] s = {
            (byte) 0xFF, (byte) 0xE1, 0, 34,                 // APP1, lunghezza 34
            'E', 'x', 'i', 'f', 0, 0,
            'M', 'M', 0, 42, 0, 0, 0, 8,                     // TIFF big-endian, IFD0 a offset 8
            0, 1,                                            // una voce
            0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0,   // Orientation, SHORT, 1 valore
            0, 0, 0, 0                                       // nessuna IFD successiva
        };
        return s;
    }

    // ---------------------------------------------------------------- PNG

    /** Chunk ancillari innocui che servono alla resa (trasparenza, colori, animazione APNG). */
    private static final Set<String> PNG_KEEP = Set.of(
            "tRNS", "gAMA", "cHRM", "sRGB", "iCCP", "sBIT", "pHYs", "bKGD", "acTL", "fcTL", "fdAT");

    private static byte[] stripPng(byte[] b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(b.length);
        out.write(b, 0, 8);
        int pos = 8;
        boolean first = true;
        while (true) {
            long len = u32(b, pos, false);
            if (len > b.length - pos - 12) throw new IllegalArgumentException("PNG danneggiato");
            String type = new String(b, pos + 4, 4, StandardCharsets.US_ASCII);
            if (first && !type.equals("IHDR")) throw new IllegalArgumentException("PNG danneggiato");
            first = false;
            int total = 12 + (int) len;
            boolean critical = Character.isUpperCase(type.charAt(0));
            if (critical || PNG_KEEP.contains(type)) out.write(b, pos, total);
            pos += total;
            if (type.equals("IEND")) return out.toByteArray();   // il resto si scarta
        }
    }

    // ---------------------------------------------------------------- WebP

    /** Chunk dell'immagine vera e propria; EXIF, XMP e ogni altro chunk si scartano. */
    private static final Set<String> WEBP_KEEP = Set.of("VP8 ", "VP8L", "VP8X", "ALPH", "ANIM", "ANMF", "ICCP");

    private static byte[] stripWebp(byte[] b) {
        long riffEnd = 8 + u32(b, 4, true);
        if (riffEnd > b.length) throw new IllegalArgumentException("WebP danneggiato");
        ByteArrayOutputStream out = new ByteArrayOutputStream(b.length);
        out.write(b, 0, 12);                                 // RIFF, dimensione (corretta dopo), WEBP
        int pos = 12;
        while (pos + 8 <= riffEnd) {
            String type = new String(b, pos, 4, StandardCharsets.US_ASCII);
            long size = u32(b, pos + 4, true);
            long total = 8 + size + (size & 1);              // i chunk dispari hanno un byte di riempimento
            if (pos + 8 + size > riffEnd) throw new IllegalArgumentException("WebP danneggiato");
            total = Math.min(total, riffEnd - pos);
            if (WEBP_KEEP.contains(type)) {
                int at = out.size();
                out.write(b, pos, (int) total);
                if (type.equals("VP8X")) {
                    byte[] sofar = out.toByteArray();
                    sofar[at + 8] &= ~0x0C;                  // via i flag "ha EXIF" e "ha XMP"
                    out.reset();
                    out.writeBytes(sofar);
                }
            }
            pos += (int) total;
        }
        byte[] r = out.toByteArray();
        int riffSize = r.length - 8;
        r[4] = (byte) riffSize;
        r[5] = (byte) (riffSize >>> 8);
        r[6] = (byte) (riffSize >>> 16);
        r[7] = (byte) (riffSize >>> 24);
        return r;
    }

    // ---------------------------------------------------------------- utilità

    private static boolean startsWith(byte[] b, int offset, int... signature) {
        if (b.length < offset + signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((b[offset + i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }

    private static boolean startsWith(byte[] b, int offset, byte[] signature) {
        if (b.length < offset + signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if (b[offset + i] != signature[i]) return false;
        }
        return true;
    }

    private static int u16(byte[] b, int p, boolean little) {
        return little ? (b[p] & 0xFF) | (b[p + 1] & 0xFF) << 8
                      : (b[p] & 0xFF) << 8 | (b[p + 1] & 0xFF);
    }

    private static long u32(byte[] b, int p, boolean little) {
        return little ? (long) u16(b, p + 2, true) << 16 | u16(b, p, true)
                      : (long) u16(b, p, false) << 16 | u16(b, p + 2, false);
    }
}
