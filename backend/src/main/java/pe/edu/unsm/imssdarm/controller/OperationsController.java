package pe.edu.unsm.imssdarm.controller;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.service.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OperationsController {
    private final OperationsService operations;
    private final TransferService transfers;
    private final MinistryService ministry;

    // Aportes con filtro por iglesia y rango de fechas; incluye el nombre del feligrés.
    @GetMapping("/aportes")
    public List<Map<String,Object>> contributions(@RequestParam(required=false) Long unidadId,
            @RequestParam(required=false) String desde,@RequestParam(required=false) String hasta,
            @RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return operations.contributions(unidadId,day(desde),day(hasta),limite,despues);
    }

    private static java.time.LocalDate day(String value) {
        if (value == null || value.isBlank()) return null;
        try { return java.time.LocalDate.parse(value); }
        catch (java.time.format.DateTimeParseException e) { throw pe.edu.unsm.imssdarm.exception.ApiError.bad("Fecha inválida: use AAAA-MM-DD."); }
    }

    @GetMapping("/{recurso:bienes|instituciones|aportes|actividades|elecciones}")
    public List<Map<String,Object>> list(@PathVariable String recurso,@RequestParam(required=false) Long unidadId,
            @RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return operations.list(recurso,unidadId,limite,despues);
    }

    @GetMapping("/{recurso:bienes|instituciones|aportes|actividades|elecciones}/{id}")
    public Map<String,Object> read(@PathVariable String recurso,@PathVariable long id) { return operations.read(recurso,id); }

    @PostMapping("/{recurso:bienes|instituciones}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> add(@PathVariable String recurso,@RequestBody Map<String,Object> body) { return operations.simple(recurso,null,body); }

    @PatchMapping("/{recurso:bienes|instituciones}/{id}")
    public Map<String,Object> edit(@PathVariable String recurso,@PathVariable long id,@RequestBody Map<String,Object> body) {
        return operations.simple(recurso,id,body);
    }

    @PostMapping("/bienes/{id}/movimientos")
    public Map<String,Object> assetMove(@PathVariable long id,@RequestBody Map<String,Object> body) { return operations.assetMove(id,body); }

    @PostMapping("/aportes")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> contribution(@RequestBody Map<String,Object> body,
            @RequestHeader(name="Idempotency-Key",required=false) String key) { return operations.contribution(body,key); }

    @PostMapping("/aportes/{id}/anular")
    public Map<String,Object> annul(@PathVariable long id,@RequestBody Map<String,Object> body) { return operations.annul(id,body); }

    @PostMapping("/actividades")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> activity(@RequestBody Map<String,Object> body) { return ministry.activity(null,body); }

    @PatchMapping("/actividades/{id}")
    public Map<String,Object> activityEdit(@PathVariable long id,@RequestBody Map<String,Object> body) { return ministry.activity(id,body); }

    @PostMapping("/{recurso:instituciones|actividades|elecciones}/{id}/{accion:archivar|restaurar}")
    public Map<String,Object> archive(@PathVariable String recurso,@PathVariable long id,
            @PathVariable String accion,@RequestBody(required=false) Map<String,Object> body) {
        return operations.archive(recurso,id,body==null?Map.of():body,accion.equals("restaurar"));
    }

    @PostMapping("/elecciones")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> elections(@RequestBody Map<String,Object> body) { return ministry.election(body); }

    @PostMapping("/elecciones/{id}/oficiales")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> official(@PathVariable long id,@RequestBody Map<String,Object> body) { return ministry.official(id,body); }

    @PostMapping("/elecciones/{id}/oficiales/{oficial}/cese")
    public Map<String,Object> endOfficial(@PathVariable long id,@PathVariable long oficial,@RequestBody Map<String,Object> body) {
        return ministry.endOfficial(id,oficial,body);
    }

    @GetMapping("/traslados")
    public List<Map<String,Object>> transfers(@RequestParam(required=false) String estado,
            @RequestParam(defaultValue="50") int limite,@RequestParam(defaultValue="0") long despues) {
        return transfers.list(estado,limite,despues);
    }

    @GetMapping("/traslados/{id}")
    public Map<String,Object> transfer(@PathVariable long id) { return transfers.read(id); }

    @PostMapping("/traslados")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> transferCreate(@RequestBody Map<String,Object> body) { return transfers.create(body); }

    @PostMapping("/traslados/{id}/resolver")
    public Map<String,Object> transferResolve(@PathVariable long id,@RequestBody Map<String,Object> body) { return transfers.resolve(id,body); }
}
