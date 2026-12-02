package pe.edu.unsm.imssdarm.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.dto.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;
import pe.edu.unsm.imssdarm.service.Access;
import pe.edu.unsm.imssdarm.service.CredentialVault;

import static pe.edu.unsm.imssdarm.dto.Input.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {
    private final Access access;
    private final Db db;
    private final CredentialVault vault;

    @GetMapping("/salud")
    public Map<String, Object> health() {
        db.count("SELECT 1", map());
        return map("estado", "ok");
    }

    @GetMapping("/auth/csrf")
    public Map<String, Object> csrf(CsrfToken token) {
        return map("token", token.getToken(), "header", token.getHeaderName(), "parametro", token.getParameterName());
    }

    @GetMapping("/auth/yo")
    public Map<String, Object> me() {
        long actor = access.actor();
        var user = db.one("""
            SELECT id,nombre_usuario,nombres,apellidos,correo,idioma_codigo,foto_referencia,version_fila
            FROM usuario_administrativo WHERE id=:id
            """, map("id", actor));
        user.put("administrador_global", access.root(actor));
        user.put("asignaciones", db.rows("""
            SELECT a.id,a.unidad_id,u.nombre AS unidad,a.incluye_descendientes,a.perfil_id,p.nombre AS perfil
            FROM usuario_asignacion_perfil a JOIN perfil p ON p.id=a.perfil_id
            JOIN unidad_organizativa u ON u.id=a.unidad_id
            WHERE a.usuario_id=:id AND a.revocado_en IS NULL AND p.archivado_en IS NULL
            AND u.archivado_en IS NULL AND a.vigente_desde<=UTC_TIMESTAMP(6)
            AND (a.vigente_hasta IS NULL OR a.vigente_hasta>UTC_TIMESTAMP(6))
            """, map("id", actor)));
        user.put("permisos", db.rows("""
            SELECT DISTINCT a.unidad_id,a.perfil_id,pp.modulo_codigo,pp.accion
            FROM usuario_asignacion_perfil a JOIN perfil p ON p.id=a.perfil_id AND p.archivado_en IS NULL
            JOIN unidad_organizativa u ON u.id=a.unidad_id AND u.archivado_en IS NULL
            JOIN perfil_permiso pp ON pp.perfil_id=a.perfil_id AND pp.archivado_en IS NULL
            JOIN modulo m ON m.codigo=pp.modulo_codigo AND m.archivado_en IS NULL
            JOIN accion_permiso ap ON ap.codigo=pp.accion AND ap.archivado_en IS NULL
            WHERE a.usuario_id=:id AND a.revocado_en IS NULL AND a.vigente_desde<=UTC_TIMESTAMP(6)
            AND (a.vigente_hasta IS NULL OR a.vigente_hasta>UTC_TIMESTAMP(6))
            """, map("id", actor)));
        return user;
    }

    @PatchMapping("/auth/yo")
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> edit(@RequestBody Map<String, Object> body) {
        allow(body, "nombres", "apellidos", "correo", "idioma_codigo", "foto_referencia", "version_fila");
        long actor = access.actor();
        long version = integer(body, "version_fila");
        var fields = pick(body, "nombres", "apellidos", "correo", "idioma_codigo", "foto_referencia");
        fields.put("version_fila", version + 1);
        if (db.update("usuario_administrativo", fields, "id=:id AND version_fila=:prev", map("id", actor, "prev", version)) != 1) {
            throw ApiError.conflict("El perfil cambió. Vuelva a consultarlo.");
        }
        access.audit(null, "EDITAR", "USUARIO", actor);
        return me();
    }

    @PostMapping("/auth/contrasena")
    public ResponseEntity<Void> password(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        allow(body, "actual", "nueva");
        var actor = access.principal();
        vault.checkCurrent(actor.getIdentity(), text(body, "actual"));
        access.audit(null, "CAMBIAR_CONTRASENA", "USUARIO", actor.getId());
        vault.assign(actor.getIdentity(), text(body, "nueva"));
        request.getSession(false).invalidate();
        return ResponseEntity.noContent().build();
    }
}
