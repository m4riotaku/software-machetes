package pe.edu.unsm.imssdarm.controller;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.service.OrganizationService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OrganizationController {
    private final OrganizationService service;

    @GetMapping("/unidades")
    public List<Map<String,Object>> list(@RequestParam(required=false) Integer nivel,
            @RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return service.list(nivel,limite,despues);
    }

    @GetMapping("/iglesias")
    public List<Map<String,Object>> churches(@RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return service.list(5,limite,despues);
    }

    @GetMapping("/unidades/{id}")
    public Map<String,Object> read(@PathVariable long id) { return service.read(id); }

    @GetMapping("/unidades/{id}/historial")
    public Map<String,Object> history(@PathVariable long id,@RequestParam(defaultValue="50") int limite,
            @RequestParam(defaultValue="0") long antes) { return service.history(id,limite,antes); }

    @PostMapping("/unidades")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(@RequestBody Map<String,Object> body) { return service.create(body); }

    @PatchMapping("/unidades/{id}")
    public Map<String,Object> edit(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.edit(id,body); }

    @PostMapping("/unidades/{id}/mover")
    public Map<String,Object> move(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.move(id,body); }

    @PostMapping({"/unidades/{id}/archivar","/iglesias/{id}/baja"})
    public Map<String,Object> archive(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.archive(id,body,false); }

    @PostMapping("/unidades/{id}/restaurar")
    public Map<String,Object> restore(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.archive(id,body,true); }

    @PutMapping("/unidades/{id}/traducciones/{idioma}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void translation(@PathVariable long id,@PathVariable String idioma,@RequestBody Map<String,Object> body) {
        service.translation(id,idioma,body);
    }

    @PutMapping("/unidades/{id}/configuracion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void preferences(@PathVariable long id,@RequestBody Map<String,Object> body) { service.preferences(id,body); }
}
