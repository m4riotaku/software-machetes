package pe.edu.unsm.imssdarm.util;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.springframework.stereotype.Component;

/**
 * Compone los documentos oficiales con formato de documento real:
 * el certificado de bautismo en A4 horizontal con marco y firmas, y las
 * constancias, cartas y actas en A4 vertical con membrete.
 */
@Component
public class DocumentPdf {
    /** Un tramo de texto: normal o resaltado (negrita). */
    public record Run(String text, boolean strong) {
        public static Run plain(String t) { return new Run(t, false); }
        public static Run bold(String t) { return new Run(t, true); }
    }

    /** Contenido de un documento; los campos vacíos simplemente no se dibujan. */
    public static final class Spec {
        boolean certificate;
        String kicker = "", title = "", lead = "", name = "", verse = "", note = "";
        List<Run> body = new ArrayList<>();
        List<String[]> details = new ArrayList<>();
        String[] tableHead;
        List<String[]> table = new ArrayList<>();
        List<String[]> signatures = new ArrayList<>();
        String issuer = "";
        List<String> hierarchy = new ArrayList<>();

        public static Spec certificate() { var s = new Spec(); s.certificate = true; return s; }
        public static Spec letter() { return new Spec(); }
        public Spec kicker(String v) { kicker = v; return this; }
        public Spec title(String v) { title = v; return this; }
        public Spec lead(String v) { lead = v; return this; }
        public Spec name(String v) { name = v; return this; }
        public Spec body(Run... runs) { body.addAll(Arrays.asList(runs)); return this; }
        public Spec verse(String v) { verse = v; return this; }
        public Spec note(String v) { note = v; return this; }
        public Spec detail(String label, Object value) { details.add(new String[]{label, Objects.toString(value, "—")}); return this; }
        public Spec table(String[] head, List<String[]> rows) { tableHead = head; table = rows; return this; }
        public Spec sign(String line1, String line2) { signatures.add(new String[]{line1, line2}); return this; }
        public Spec issuer(String unit, List<String> parents) { issuer = unit; hierarchy = parents; return this; }
    }

    private static final Color DENIM = new Color(0, 58, 93);
    private static final Color INK = new Color(33, 41, 52);
    private static final Color INK_2 = new Color(88, 98, 112);
    private static final Color INK_3 = new Color(130, 138, 150);
    private static final Color GOLD = new Color(168, 130, 58);
    private static final Color GOLD_SOFT = new Color(214, 191, 140);
    private static final Color CREAM = new Color(251, 248, 240);
    private static final Color LINE = new Color(226, 220, 206);
    private static final Locale ES = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES);

    private final PDFont serif = new PDType1Font(Standard14Fonts.FontName.TIMES_ROMAN);
    private final PDFont serifBold = new PDType1Font(Standard14Fonts.FontName.TIMES_BOLD);
    private final PDFont serifItalic = new PDType1Font(Standard14Fonts.FontName.TIMES_ITALIC);
    private final PDFont sans = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private final PDFont sansBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private final byte[] logo = loadLogo();

    public static String longDate(Object value) {
        if (value == null) return "—";
        String s = value.toString();
        try { return LocalDate.parse(s.substring(0, Math.min(10, s.length()))).format(LONG); }
        catch (RuntimeException e) { return s; }
    }

    public byte[] render(Spec spec, String folio, LocalDate issued) {
        try (var pdf = new PDDocument(); var out = new ByteArrayOutputStream()) {
            var image = logo == null ? null : PDImageXObject.createFromByteArray(pdf, logo, "logo");
            if (spec.certificate) certificate(pdf, image, spec, folio, issued);
            else letter(pdf, image, spec, folio, issued);
            pdf.getDocumentInformation().setTitle(spec.title + " · " + folio);
            pdf.getDocumentInformation().setAuthor(spec.issuer);
            pdf.getDocumentInformation().setCreator("IMSSDARM");
            pdf.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo preparar el documento.", ex);
        }
    }

    // ------------------------------------------------------------------ certificado

    private void certificate(PDDocument pdf, PDImageXObject image, Spec s, String folio, LocalDate issued) throws IOException {
        var size = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
        var page = new PDPage(size);
        pdf.addPage(page);
        float w = size.getWidth(), hgt = size.getHeight(), cx = w / 2;
        try (var cs = new PDPageContentStream(pdf, page)) {
            fillRect(cs, CREAM, 0, 0, w, hgt);
            // Marco: filete exterior denim, doble filete dorado y esquinas con rombo.
            strokeRect(cs, DENIM, 2.2f, 18, 18, w - 36, hgt - 36);
            strokeRect(cs, GOLD, 0.9f, 27, 27, w - 54, hgt - 54);
            strokeRect(cs, GOLD_SOFT, 0.4f, 31, 31, w - 62, hgt - 62);
            for (float[] c : new float[][]{{27, 27}, {w - 27, 27}, {27, hgt - 27}, {w - 27, hgt - 27}}) {
                fillRect(cs, CREAM, c[0] - 9, c[1] - 9, 18, 18);
                diamond(cs, GOLD, c[0], c[1], 6.5f);
                diamond(cs, CREAM, c[0], c[1], 2.6f);
            }
            if (image != null) {
                watermark(cs, image, cx, hgt / 2 - 18, 300);
                float lw = 50, lh = lw * image.getHeight() / image.getWidth();
                cs.drawImage(image, cx - lw / 2, hgt - 58 - lh, lw, lh);
            }
            float y = hgt - 128;
            centered(cs, sansBold, 10, DENIM, 2.4f, "IGLESIA ADVENTISTA DEL SÉPTIMO DÍA", cx, y);
            y -= 15;
            centered(cs, sans, 8.5f, INK_3, 0.5f, String.join("  ·  ", hierarchyWithIssuer(s)), cx, y);
            y -= 46;
            centered(cs, serifItalic, 42, DENIM, 0, s.title, cx, y);
            y -= 18;
            ornament(cs, cx, y, 120);
            y -= 32;
            centered(cs, serif, 13, INK_2, 0, s.lead, cx, y);
            y -= 38;
            centered(cs, serifBold, 30, DENIM, 0.3f, s.name, cx, y);
            y -= 12;
            line(cs, GOLD, 0.6f, cx - 200, y, cx + 200, y);
            y -= 24;
            y = paragraph(cs, s.body, 13, 19, cx, y, 590, true);
            if (!s.verse.isBlank()) {
                y -= 8;
                for (String l : wrapPlain(s.verse, serifItalic, 10.5f, 520)) {
                    centered(cs, serifItalic, 10.5f, INK_3, 0, l, cx, y);
                    y -= 14;
                }
            }
            // Firmas a los lados y el lugar del sello al centro.
            float sy = 112;
            float[] xs = s.signatures.size() > 1 ? new float[]{cx - 235, cx + 235} : new float[]{cx};
            for (int i = 0; i < xs.length && i < s.signatures.size(); i++) signature(cs, xs[i], sy, 190, s.signatures.get(i));
            seal(cs, cx, sy + 8);
            footer(cs, folio, issued, s.issuer, 46, 42, w - 46, 8);
        }
    }

    // ------------------------------------------------------------------ carta / constancia / acta

    private void letter(PDDocument pdf, PDImageXObject image, Spec s, String folio, LocalDate issued) throws IOException {
        var size = PDRectangle.A4;
        float w = size.getWidth(), hgt = size.getHeight(), left = 64, right = w - 64, width = right - left;
        List<PDPage> pages = new ArrayList<>();
        var page = new PDPage(size);
        pdf.addPage(page);
        pages.add(page);
        var cs = new PDPageContentStream(pdf, page);
        try {
            float y = letterhead(cs, image, s, folio, w, hgt, left, right, true);
            if (!s.kicker.isBlank()) { text(cs, sansBold, 8.5f, GOLD, 2.2f, s.kicker.toUpperCase(ES), left, y); y -= 34; }
            text(cs, serifItalic, 30, DENIM, 0, s.title, left, y);
            y -= 30;
            y = paragraph(cs, s.body, 12, 18, left, y, width, false);
            y -= 10;
            for (String[] d : s.details) {
                List<String> value = wrapPlain(d[1], serif, 12, width - 150);
                float rowH = 10 + value.size() * 15;
                line(cs, LINE, 0.6f, left, y, right, y);
                text(cs, sansBold, 7.5f, INK_3, 1.1f, d[0].toUpperCase(ES), left, y - 17);
                float vy = y - 17;
                for (String l : value) { text(cs, serif, 12, INK, 0, l, left + 150, vy); vy -= 15; }
                y -= rowH + 6;
            }
            if (!s.details.isEmpty()) { line(cs, LINE, 0.6f, left, y, right, y); y -= 22; }

            if (s.tableHead != null && !s.table.isEmpty()) {
                float[] cols = s.tableHead.length == 3 ? new float[]{0, 34, width * 0.62f} : new float[]{0, width * 0.42f};
                y = tableHead(cs, s.tableHead, cols, left, right, y);
                for (int i = 0; i < s.table.size(); i++) {
                    if (y < 190) {
                        cs.close();
                        page = new PDPage(size);
                        pdf.addPage(page);
                        pages.add(page);
                        cs = new PDPageContentStream(pdf, page);
                        y = letterhead(cs, image, s, folio, w, hgt, left, right, false);
                        y = tableHead(cs, s.tableHead, cols, left, right, y);
                    }
                    String[] row = s.table.get(i);
                    if (i % 2 == 1) fillRect(cs, new Color(248, 245, 238), left, y - 20, width, 22);
                    for (int c = 0; c < row.length && c < cols.length; c++) {
                        float max = (c + 1 < cols.length ? cols[c + 1] : width) - cols[c] - 8;
                        text(cs, c == 0 && cols.length == 3 ? sans : serif, c == 0 && cols.length == 3 ? 9 : 11.5f,
                            c == 0 && cols.length == 3 ? INK_3 : INK, 0, fit(row[c], serif, 11.5f, max), left + cols[c] + 4, y - 14);
                    }
                    y -= 22;
                }
                line(cs, LINE, 0.6f, left, y, right, y);
                y -= 24;
            }
            if (!s.note.isBlank()) {
                for (String l : wrapPlain(s.note, serifItalic, 10, width)) { text(cs, serifItalic, 10, INK_2, 0, l, left, y); y -= 14; }
            }
            if (y < 200) {
                cs.close();
                page = new PDPage(size);
                pdf.addPage(page);
                pages.add(page);
                cs = new PDPageContentStream(pdf, page);
                letterhead(cs, image, s, folio, w, hgt, left, right, false);
            }
            text(cs, serif, 11, INK_2, 0, s.issuer + ", " + issued.format(LONG) + ".", left, 196);
            float sy = 112;
            if (s.signatures.size() > 1) {
                signature(cs, left + 95, sy, 180, s.signatures.get(0));
                signature(cs, right - 95, sy, 180, s.signatures.get(1));
            } else if (!s.signatures.isEmpty()) {
                signature(cs, left + 95, sy, 180, s.signatures.get(0));
            }
        } finally {
            cs.close();
        }
        for (int i = 0; i < pages.size(); i++) {
            try (var fc = new PDPageContentStream(pdf, pages.get(i), PDPageContentStream.AppendMode.APPEND, true)) {
                line(fc, GOLD_SOFT, 0.5f, left, 60, right, 60);
                footer(fc, folio, issued, "Página " + (i + 1) + " de " + pages.size(), left, 44, right, 7.5f);
            }
        }
    }

    private float letterhead(PDPageContentStream cs, PDImageXObject image, Spec s, String folio, float w, float hgt,
                             float left, float right, boolean first) throws IOException {
        float top = hgt - 56;
        float lw = 38;
        if (image != null) cs.drawImage(image, left, top - lw * image.getHeight() / image.getWidth(), lw, lw * image.getHeight() / image.getWidth());
        text(cs, sansBold, 9, DENIM, 1.8f, "IGLESIA ADVENTISTA DEL SÉPTIMO DÍA", left + 50, top - 12);
        text(cs, serif, 11.5f, INK, 0, s.issuer, left + 50, top - 27);
        String chain = String.join("  ·  ", s.hierarchy);
        if (!chain.isBlank()) text(cs, sans, 7.5f, INK_3, 0.3f, fit(chain, sans, 7.5f, right - left - 200), left + 50, top - 39);
        rightText(cs, sansBold, 7, INK_3, 1.2f, "FOLIO", right, top - 12);
        rightText(cs, sans, 9, DENIM, 0.2f, folio, right, top - 25);
        float y = top - 58;
        line(cs, DENIM, 1.4f, left, y, right, y);
        line(cs, GOLD, 0.5f, left, y - 3.5f, right, y - 3.5f);
        return first ? y - 48 : y - 34;
    }

    private float tableHead(PDPageContentStream cs, String[] head, float[] cols, float left, float right, float y) throws IOException {
        line(cs, DENIM, 0.9f, left, y, right, y);
        for (int c = 0; c < head.length && c < cols.length; c++) text(cs, sansBold, 7.5f, DENIM, 1.1f, head[c].toUpperCase(ES), left + cols[c] + 4, y - 15);
        line(cs, LINE, 0.6f, left, y - 22, right, y - 22);
        return y - 22;
    }

    // ------------------------------------------------------------------ piezas comunes

    private List<String> hierarchyWithIssuer(Spec s) {
        var all = new ArrayList<>(s.hierarchy);
        all.add(s.issuer);
        return all;
    }

    private void signature(PDPageContentStream cs, float cx, float y, float width, String[] lines) throws IOException {
        line(cs, INK_2, 0.6f, cx - width / 2, y, cx + width / 2, y);
        centered(cs, serifBold, 11, INK, 0, fit(lines[0], serifBold, 11, width + 30), cx, y - 15);
        if (lines.length > 1) centered(cs, sans, 7.5f, INK_3, 1, lines[1].toUpperCase(ES), cx, y - 27);
    }

    private void seal(PDPageContentStream cs, float cx, float cy) throws IOException {
        cs.setStrokingColor(GOLD);
        cs.setLineWidth(1);
        circle(cs, cx, cy, 36);
        cs.stroke();
        cs.setLineWidth(0.4f);
        cs.setLineDashPattern(new float[]{2, 2}, 0);
        circle(cs, cx, cy, 31);
        cs.stroke();
        cs.setLineDashPattern(new float[]{}, 0);
        centered(cs, sans, 6, GOLD, 1.4f, "SELLO", cx, cy - 2);
    }

    private void footer(PDPageContentStream cs, String folio, LocalDate issued, String rightLabel,
                        float left, float y, float right, float size) throws IOException {
        text(cs, sans, size, INK_3, 0.3f, "Folio " + folio, left, y);
        centered(cs, sans, size, INK_3, 0.3f, "Emitido el " + issued.format(LONG) + " · IMSSDARM", (left + right) / 2, y);
        rightText(cs, sans, size, INK_3, 0.3f, rightLabel, right, y);
    }

    private void ornament(PDPageContentStream cs, float cx, float y, float half) throws IOException {
        line(cs, GOLD, 0.7f, cx - half, y, cx - 10, y);
        line(cs, GOLD, 0.7f, cx + 10, y, cx + half, y);
        diamond(cs, GOLD, cx, y, 4);
        diamond(cs, GOLD, cx - half - 5, y, 1.8f);
        diamond(cs, GOLD, cx + half + 5, y, 1.8f);
    }

    private void watermark(PDPageContentStream cs, PDImageXObject image, float cx, float cy, float width) throws IOException {
        var gs = new PDExtendedGraphicsState();
        gs.setNonStrokingAlphaConstant(0.045f);
        gs.setStrokingAlphaConstant(0.045f);
        cs.saveGraphicsState();
        cs.setGraphicsStateParameters(gs);
        float hh = width * image.getHeight() / image.getWidth();
        cs.drawImage(image, cx - width / 2, cy - hh / 2, width, hh);
        cs.restoreGraphicsState();
    }

    /** Texto con tramos en negrita, ajustado al ancho; centrado o alineado a la izquierda. */
    private float paragraph(PDPageContentStream cs, List<Run> runs, float size, float leading,
                            float x, float y, float width, boolean center) throws IOException {
        record Word(String text, PDFont font) {}
        List<Word> words = new ArrayList<>();
        for (Run r : runs) {
            for (String t : clean(r.text(), r.strong() ? serifBold : serif).split(" ")) if (!t.isEmpty()) words.add(new Word(t, r.strong() ? serifBold : serif));
        }
        float space = serif.getStringWidth(" ") / 1000 * size;
        List<List<Word>> lines = new ArrayList<>();
        List<Word> current = new ArrayList<>();
        float used = 0;
        for (Word wd : words) {
            float ww = wd.font().getStringWidth(wd.text()) / 1000 * size;
            if (!current.isEmpty() && used + space + ww > width) { lines.add(current); current = new ArrayList<>(); used = 0; }
            used += (current.isEmpty() ? 0 : space) + ww;
            current.add(wd);
        }
        if (!current.isEmpty()) lines.add(current);
        for (var ln : lines) {
            float lineW = 0;
            for (int i = 0; i < ln.size(); i++) lineW += ln.get(i).font().getStringWidth(ln.get(i).text()) / 1000 * size + (i > 0 ? space : 0);
            float cx = center ? x - lineW / 2 : x;
            cs.beginText();
            cs.setNonStrokingColor(INK);
            cs.newLineAtOffset(cx, y);
            for (int i = 0; i < ln.size(); i++) {
                Word wd = ln.get(i);
                cs.setFont(wd.font(), size);
                cs.showText((i > 0 ? " " : "") + wd.text());
            }
            cs.endText();
            y -= leading;
        }
        return y;
    }

    private List<String> wrapPlain(String value, PDFont font, float size, float width) throws IOException {
        List<String> out = new ArrayList<>();
        String line = "";
        for (String word : clean(value, font).split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.getStringWidth(next) / 1000 * size > width) { out.add(line); line = word; }
            else line = next;
        }
        if (!line.isEmpty()) out.add(line);
        if (out.isEmpty()) out.add("—");
        return out;
    }

    private String fit(String value, PDFont font, float size, float width) throws IOException {
        String s = clean(value, font);
        if (font.getStringWidth(s) / 1000 * size <= width) return s;
        while (s.length() > 1 && font.getStringWidth(s + "…") / 1000 * size > width) s = s.substring(0, s.length() - 1);
        return s.strip() + "…";
    }

    private void text(PDPageContentStream cs, PDFont font, float size, Color color, float tracking, String value, float x, float y) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(color);
        cs.setCharacterSpacing(tracking);
        cs.newLineAtOffset(x, y);
        cs.showText(clean(value, font));
        cs.setCharacterSpacing(0);
        cs.endText();
    }

    private float width(PDFont font, float size, float tracking, String value) throws IOException {
        String s = clean(value, font);
        return font.getStringWidth(s) / 1000 * size + tracking * Math.max(0, s.length() - 1);
    }

    private void centered(PDPageContentStream cs, PDFont font, float size, Color color, float tracking, String value, float cx, float y) throws IOException {
        text(cs, font, size, color, tracking, value, cx - width(font, size, tracking, value) / 2, y);
    }

    private void rightText(PDPageContentStream cs, PDFont font, float size, Color color, float tracking, String value, float right, float y) throws IOException {
        text(cs, font, size, color, tracking, value, right - width(font, size, tracking, value), y);
    }

    /** Deja solo caracteres que la fuente estándar puede dibujar. */
    private String clean(String value, PDFont font) {
        if (value == null) return "";
        var sb = new StringBuilder();
        value.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").strip().codePoints().forEach(cp -> {
            String ch = new String(Character.toChars(cp));
            try { font.encode(ch); sb.append(ch); } catch (IOException | IllegalArgumentException e) { sb.append('?'); }
        });
        return sb.toString();
    }

    private void line(PDPageContentStream cs, Color color, float width, float x1, float y1, float x2, float y2) throws IOException {
        cs.setStrokingColor(color);
        cs.setLineWidth(width);
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
    }

    private void fillRect(PDPageContentStream cs, Color color, float x, float y, float w, float h) throws IOException {
        cs.setNonStrokingColor(color);
        cs.addRect(x, y, w, h);
        cs.fill();
    }

    private void strokeRect(PDPageContentStream cs, Color color, float width, float x, float y, float w, float h) throws IOException {
        cs.setStrokingColor(color);
        cs.setLineWidth(width);
        cs.addRect(x, y, w, h);
        cs.stroke();
    }

    private void diamond(PDPageContentStream cs, Color color, float cx, float cy, float r) throws IOException {
        cs.setNonStrokingColor(color);
        cs.moveTo(cx, cy + r);
        cs.lineTo(cx + r, cy);
        cs.lineTo(cx, cy - r);
        cs.lineTo(cx - r, cy);
        cs.closePath();
        cs.fill();
    }

    private void circle(PDPageContentStream cs, float cx, float cy, float r) throws IOException {
        float k = 0.5523f * r;
        cs.moveTo(cx, cy + r);
        cs.curveTo(cx + k, cy + r, cx + r, cy + k, cx + r, cy);
        cs.curveTo(cx + r, cy - k, cx + k, cy - r, cx, cy - r);
        cs.curveTo(cx - k, cy - r, cx - r, cy - k, cx - r, cy);
        cs.curveTo(cx - r, cy + k, cx - k, cy + r, cx, cy + r);
        cs.closePath();
    }

    private static byte[] loadLogo() {
        try (InputStream in = DocumentPdf.class.getResourceAsStream("/documentos/logo.png")) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }
}
