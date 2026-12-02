package pe.edu.unsm.imssdarm.service;

import java.io.*;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class TabularFiles {
    public byte[] excel(String sheetName,List<String> headings,List<Map<String,Object>> rows) {
        try (Workbook book=new XSSFWorkbook(); var out=new ByteArrayOutputStream()) {
            var sheet=book.createSheet(sheetName);
            var header=sheet.createRow(0);
            var font=book.createFont();
            font.setBold(true);
            var style=book.createCellStyle();
            style.setFont(font);
            for (int i=0;i<headings.size();i++) {
                var cell=header.createCell(i);
                cell.setCellValue(headings.get(i));
                cell.setCellStyle(style);
                sheet.setColumnWidth(i,22*256);
            }
            int r=1;
            for (var data:rows) {
                var row=sheet.createRow(r++);
                for (int c=0;c<headings.size();c++) {
                    Object value=data.get(headings.get(c));
                    var cell=row.createCell(c);
                    if (value instanceof Number number && number.toString().replace(".","").length()<=15) {
                        cell.setCellValue(number.doubleValue());
                    } else if (value!=null) cell.setCellValue(render(value));
                }
            }
            sheet.createFreezePane(0,1);
            book.write(out);
            return out.toByteArray();
        } catch (IOException ex) { throw new IllegalStateException("No se pudo preparar el Excel.",ex); }
    }

    public byte[] pdf(String title,List<String> lines) {
        try (var pdf=new PDDocument();var out=new ByteArrayOutputStream()) {
            List<String> wrapped=new ArrayList<>();
            for (String line:lines) wrap(printable(line),wrapped);
            if (wrapped.isEmpty()) wrapped.add("Sin registros.");
            var regular=new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            var bold=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            int perPage=47;
            for (int start=0;start<wrapped.size();start+=perPage) {
                var page=new PDPage(PDRectangle.A4);
                pdf.addPage(page);
                try (var content=new PDPageContentStream(pdf,page)) {
                    content.beginText();
                    content.setFont(bold,15);
                    content.newLineAtOffset(43,794);
                    content.showText(printable(title));
                    content.setFont(regular,9);
                    content.newLineAtOffset(0,-25);
                    int end=Math.min(start+perPage,wrapped.size());
                    for (int i=start;i<end;i++) {
                        content.showText(wrapped.get(i));
                        content.newLineAtOffset(0,-14);
                    }
                    content.newLineAtOffset(0,-12);
                    content.showText("IMSSDARM  |  Página "+(start/perPage+1));
                    content.endText();
                }
            }
            pdf.save(out);
            return out.toByteArray();
        } catch (IOException ex) { throw new IllegalStateException("No se pudo preparar el PDF.",ex); }
    }

    private void wrap(String line,List<String> target) {
        while (line.length()>96) {
            int cut=line.lastIndexOf(' ',96);
            if (cut<30) cut=96;
            target.add(line.substring(0,cut));
            line=line.substring(cut).stripLeading();
        }
        target.add(line);
    }

    private String printable(String text) {
        return text.replaceAll("[\\p{Cntrl}]"," ").replaceAll("[^ -~À-ÿ¡¿°]","?");
    }

    private String render(Object value) {
        String text=value.toString();
        return text.substring(0,Math.min(32767,text.length()));
    }
}
