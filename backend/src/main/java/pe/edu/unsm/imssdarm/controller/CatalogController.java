package pe.edu.unsm.imssdarm.controller;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.service.CatalogService;

import static pe.edu.unsm.imssdarm.util.Input.text;

@RestController
@RequestMapping("/api/catalogos")
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService service;

    @GetMapping("/{recurso}")
    public List<Map<String, Object>> list(@PathVariable String recurso,
            @RequestParam(defaultValue="false") boolean archivados,
            @RequestParam(defaultValue="50") int limite, @RequestParam(defaultValue="0") int offset) {
        return service.list(recurso, archivados, limite, offset);
    }

    @GetMapping("/{recurso}/{clave}")
    public Map<String,Object> read(@PathVariable String recurso, @PathVariable String clave) { return service.read(recurso, clave); }

    @PostMapping("/{recurso}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(@PathVariable String recurso, @RequestBody Map<String,Object> body) {
        return service.save(recurso, null, body);
    }

    @PatchMapping("/{recurso}/{clave}")
    public Map<String,Object> edit(@PathVariable String recurso, @PathVariable String clave, @RequestBody Map<String,Object> body) {
        return service.save(recurso, clave, body);
    }

    @PostMapping("/{recurso}/{clave}/archivar")
    public Map<String,Object> archive(@PathVariable String recurso, @PathVariable String clave, @RequestBody Map<String,Object> body) {
        return service.archive(recurso, clave, text(body, "motivo"), false);
    }

    @PostMapping("/{recurso}/{clave}/restaurar")
    public Map<String,Object> restore(@PathVariable String recurso, @PathVariable String clave) {
        return service.archive(recurso, clave, null, true);
    }

    @GetMapping("/ministros/{id}/vigencias")
    public List<Map<String,Object>> terms(@PathVariable long id) { return service.terms(id); }

    @PostMapping("/ministros/{id}/vigencias")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> term(@PathVariable long id, @RequestBody Map<String,Object> body) { return service.term(id, body); }

    @PostMapping("/vigencias-ministro/{id}/archivar")
    public Map<String,Object> archiveTerm(@PathVariable long id, @RequestBody Map<String,Object> body) {
        return service.archiveTerm(id, text(body, "motivo"));
    }
}
