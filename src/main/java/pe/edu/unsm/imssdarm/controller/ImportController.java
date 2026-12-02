package pe.edu.unsm.imssdarm.controller;

import pe.edu.unsm.imssdarm.dto.Download;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.edu.unsm.imssdarm.service.*;

@RestController
@RequestMapping("/api/importaciones")
@RequiredArgsConstructor
public class ImportController {
    private final ImportService service;
    @GetMapping("/plantillas/{codigo}")
    public ResponseEntity<Resource> template(@PathVariable String codigo) {
        return ReportController.attachment(new Download(codigo+".xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",new ByteArrayResource(service.template(codigo))));
    }
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> load(@RequestParam String tipo,@RequestParam long unidadId,@RequestParam MultipartFile archivo) {
        return service.load(tipo,unidadId,archivo);
    }
    @GetMapping
    public List<Map<String,Object>> list(@RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return service.list(limite,despues);
    }
    @GetMapping("/{id}")
    public Map<String,Object> detail(@PathVariable long id,@RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") int offset) {
        return service.detail(id,limite,offset);
    }
    @PostMapping("/{id}/{accion:confirmar|cancelar}")
    public Map<String,Object> resolve(@PathVariable long id,@PathVariable String accion,@RequestBody Map<String,Object> body) {
        return service.resolve(id,body,accion.equals("cancelar"));
    }
}
