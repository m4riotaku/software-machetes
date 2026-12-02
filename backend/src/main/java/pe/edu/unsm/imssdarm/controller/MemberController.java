package pe.edu.unsm.imssdarm.controller;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.service.MemberService;

import static pe.edu.unsm.imssdarm.util.Input.text;

@RestController
@RequestMapping("/api/feligreses")
@RequiredArgsConstructor
public class MemberController {
    private final MemberService service;

    @GetMapping
    public List<Map<String,Object>> list(@RequestParam(required=false) Long iglesiaId,@RequestParam(required=false) String buscar,
            @RequestParam(required=false) String situacion,@RequestParam(required=false) String condicion,
            @RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return service.list(iglesiaId,buscar,situacion,condicion,limite,despues);
    }
    @GetMapping("/{id}")
    public Map<String,Object> read(@PathVariable long id) { return service.read(id); }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(@RequestBody Map<String,Object> body) { return service.create(body); }
    @PatchMapping("/{id}")
    public Map<String,Object> edit(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.edit(id,body); }
    @PostMapping("/{id}/situacion")
    public Map<String,Object> situation(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.situation(id,body); }
    @PostMapping("/{id}/bautismo")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> baptism(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.baptize(id,body); }
    @GetMapping("/{id}/historial")
    public Map<String,Object> history(@PathVariable long id) { return service.history(id); }
    @GetMapping("/{id}/curriculo/{tipo}")
    public List<Map<String,Object>> curriculum(@PathVariable long id,@PathVariable String tipo,
            @RequestParam(defaultValue="false") boolean archivados) { return service.curriculum(id,tipo,archivados); }
    @PostMapping("/{id}/curriculo/{tipo}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> addItem(@PathVariable long id,@PathVariable String tipo,@RequestBody Map<String,Object> body) {
        return service.curriculumSave(id,tipo,null,body);
    }
    @PatchMapping("/{id}/curriculo/{tipo}/{item}")
    public Map<String,Object> editItem(@PathVariable long id,@PathVariable String tipo,@PathVariable long item,
            @RequestBody Map<String,Object> body) { return service.curriculumSave(id,tipo,item,body); }
    @PostMapping("/{id}/curriculo/{tipo}/{item}/archivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable long id,@PathVariable String tipo,@PathVariable long item,@RequestBody Map<String,Object> body) {
        service.curriculumArchive(id,tipo,item,text(body,"motivo"),false);
    }
    @PostMapping("/{id}/curriculo/{tipo}/{item}/restaurar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable long id,@PathVariable String tipo,@PathVariable long item) {
        service.curriculumArchive(id,tipo,item,null,true);
    }
}
