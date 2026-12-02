package pe.edu.unsm.imssdarm.controller;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.service.AdminService;
import static pe.edu.unsm.imssdarm.util.Input.text;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService service;

    @GetMapping("/usuarios")
    public List<Map<String,Object>> users(@RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return service.users(limite,despues);
    }
    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(@RequestBody Map<String,Object> body) { return service.createUser(body); }
    @PatchMapping("/usuarios/{id}")
    public Map<String,Object> edit(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.changeUser(id,body); }
    @PostMapping("/usuarios/{id}/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@PathVariable long id,@RequestBody Map<String,Object> body) { service.reset(id,text(body,"contrasena")); }
    @PostMapping("/usuarios/{id}/{accion:archivar|restaurar}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archiveUser(@PathVariable long id,@PathVariable String accion,@RequestBody Map<String,Object> body) {
        service.archiveUser(id,body,accion.equals("restaurar"));
    }
    @GetMapping("/usuarios/{id}/asignaciones")
    public List<Map<String,Object>> assignments(@PathVariable long id) { return service.assignments(id); }
    @PostMapping("/usuarios/{id}/asignaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> assign(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.assign(id,body); }
    @PostMapping("/usuarios/{id}/asignaciones/{asignacion}/revocar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable long id,@PathVariable long asignacion,@RequestBody Map<String,Object> body) {
        service.revoke(id,asignacion,text(body,"motivo"));
    }
    @GetMapping("/perfiles")
    public List<Map<String,Object>> profiles() { return service.profiles(); }
    @PostMapping("/perfiles")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> newProfile(@RequestBody Map<String,Object> body) { return service.profile(null,body); }
    @PutMapping("/perfiles/{id}")
    public Map<String,Object> editProfile(@PathVariable long id,@RequestBody Map<String,Object> body) { return service.profile(id,body); }
    @PostMapping("/perfiles/{id}/{accion:archivar|restaurar}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archiveProfile(@PathVariable long id,@PathVariable String accion,@RequestBody(required=false) Map<String,Object> body) {
        service.archiveProfile(id,body==null?Map.of():body,accion.equals("restaurar"));
    }
    @GetMapping("/perfiles/{id}/permisos")
    public Map<String,Object> permissions(@PathVariable long id) { return service.permissions(id); }
    @PutMapping("/perfiles/{id}/permisos/{modulo}/{accion}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void permission(@PathVariable long id,@PathVariable String modulo,@PathVariable String accion,@RequestBody Map<String,Object> body) {
        service.permission(id,modulo,accion,body);
    }
    @GetMapping("/auditoria")
    public List<Map<String,Object>> audit(@RequestParam(required=false) Long unidadId,@RequestParam(defaultValue="50") int limite,
            @RequestParam(defaultValue="0") long antes) { return service.audit(unidadId,limite,antes); }
}
