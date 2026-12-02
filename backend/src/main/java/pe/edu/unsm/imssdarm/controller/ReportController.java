package pe.edu.unsm.imssdarm.controller;

import pe.edu.unsm.imssdarm.dto.Download;

import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.service.*;

import static pe.edu.unsm.imssdarm.util.Input.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reports;
    private final DocumentService documents;

    @GetMapping("/reportes/{codigo}")
    public Map<String,Object> report(@PathVariable String codigo,@RequestParam Map<String,String> filters,
            @RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long offset) {
        Map<String,Object> body=new LinkedHashMap<>(filters);
        body.remove("limite");
        body.remove("offset");
        return reports.preview(codigo,body,limite,offset);
    }
    @PostMapping("/reportes/{codigo}/exportaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> export(@PathVariable String codigo,@RequestBody Map<String,Object> body) {
        return reports.export(codigo,body);
    }
    @GetMapping("/reportes/exportaciones/{id}/archivo")
    public ResponseEntity<Resource> reportFile(@PathVariable long id) { return attachment(reports.download(id)); }
    @PostMapping("/documentos")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> issue(@RequestBody Map<String,Object> body) {
        allow(body,"tipo","referencia_id");
        return documents.issue(code(body,"tipo"),id(body,"referencia_id"));
    }
    @GetMapping("/documentos/{id}/archivo")
    public ResponseEntity<Resource> documentFile(@PathVariable long id) { return attachment(documents.download(id)); }
    @PostMapping("/documentos/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void voidDocument(@PathVariable long id,@RequestBody Map<String,Object> body) { documents.voidDocument(id,text(body,"motivo")); }

    static ResponseEntity<Resource> attachment(Download file) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.mime()))
            .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.filename(),StandardCharsets.UTF_8).build().toString())
            .cacheControl(CacheControl.noStore()).body(file.data());
    }
}
