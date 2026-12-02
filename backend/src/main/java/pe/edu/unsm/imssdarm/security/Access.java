package pe.edu.unsm.imssdarm.security;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import pe.edu.unsm.imssdarm.security.SecurityConfig.Principal;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.map;

@Service
@RequiredArgsConstructor
public class Access {
    public record Scope(String cte, String clause, Map<String, Object> bindings) {}

    private static final String ASSIGNMENT = """
        a.usuario_id=:actor AND a.revocado_en IS NULL
        AND a.vigente_desde<=UTC_TIMESTAMP(6) AND (a.vigente_hasta IS NULL OR a.vigente_hasta>UTC_TIMESTAMP(6))
        AND p.archivado_en IS NULL AND u.archivado_en IS NULL
        """;
    private final Db db;
    private final CredentialVault vault;

    public Principal principal() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Principal user)) {
            throw new ApiError(401, "SESION_REQUERIDA", "Inicie sesión.");
        }
        var current = vault.get(user.getIdentity());
        if (current == null || !current.revision().equals(user.getRevision())
                || db.count("SELECT COUNT(*) FROM usuario_administrativo WHERE id=:id AND archivado_en IS NULL",
                    map("id", user.getId())) != 1) {
            throw new ApiError(401, "SESION_VENCIDA", "Vuelva a iniciar sesión.");
        }
        return user;
    }

    public long actor() { return principal().getId(); }

    public boolean root(long actor) {
        return db.count("""
            SELECT COUNT(*) FROM usuario_asignacion_perfil a JOIN perfil p ON p.id=a.perfil_id
            JOIN unidad_organizativa u ON u.id=a.unidad_id WHERE p.nombre='ROOT' AND
            """ + ASSIGNMENT, map("actor", actor)) > 0;
    }

    public void requireRoot() {
        if (!root(actor())) throw ApiError.denied();
    }

    public void global(String module, String action) {
        long actor = actor();
        if (root(actor)) return;
        if (db.count("SELECT COUNT(*) " + grantJoins() + " AND u.nivel=1 AND a.incluye_descendientes=1",
                map("actor", actor, "module", module, "action", action)) == 0) throw ApiError.denied();
    }

    public void some(String module, String action) {
        long actor = actor();
        if (root(actor)) return;
        if (db.count("SELECT COUNT(*) " + grantJoins(), map("actor", actor, "module", module, "action", action)) == 0) {
            throw ApiError.denied();
        }
    }

    public Scope scope(String module, String action, String unitColumn) {
        long actor = actor();
        if (root(actor)) return new Scope("", "1=1", map());
        String cte = """
            WITH RECURSIVE ambito(id, incluir) AS (
                SELECT DISTINCT a.unidad_id,a.incluye_descendientes
            """ + grantJoins() + """
                UNION DISTINCT
                SELECT n.id, a.incluir FROM unidad_organizativa n JOIN ambito a ON n.padre_id=a.id
                WHERE a.incluir=1 AND n.archivado_en IS NULL
            )
            """;
        return new Scope(cte, unitColumn + " IN (SELECT id FROM ambito)", map("actor", actor, "module", module, "action", action));
    }

    public void require(String module, String action, long unit) {
        var scope = scope(module, action, "u.id");
        var params = scope.bindings();
        params.put("unit", unit);
        if (db.count(scope.cte() + "SELECT COUNT(*) FROM unidad_organizativa u WHERE u.id=:unit AND " + scope.clause(),
                params) != 1) throw ApiError.denied();
    }

    public boolean activeTree(long unit) {
        return db.count("""
            WITH RECURSIVE rama(id,padre_id,archivado_en) AS (
                SELECT id,padre_id,archivado_en FROM unidad_organizativa WHERE id=:id
                UNION ALL SELECT u.id,u.padre_id,u.archivado_en FROM unidad_organizativa u JOIN rama r ON u.id=r.padre_id
            )
            SELECT COUNT(*) FROM rama WHERE archivado_en IS NOT NULL
            """, map("id", unit)) == 0;
    }

    public void audit(Long unit, String event, String entity, Object key) {
        db.put("auditoria_evento", map("actor_id", actor(), "unidad_id", unit,
            "evento", event, "entidad", entity, "registro_clave", key.toString()));
    }

    private String grantJoins() {
        return """
            FROM usuario_asignacion_perfil a JOIN perfil p ON p.id=a.perfil_id
            JOIN unidad_organizativa u ON u.id=a.unidad_id
            JOIN perfil_permiso pp ON pp.perfil_id=p.id AND pp.modulo_codigo=:module AND pp.accion=:action
            JOIN modulo m ON m.codigo=pp.modulo_codigo AND m.archivado_en IS NULL
            JOIN accion_permiso ap ON ap.codigo=pp.accion AND ap.archivado_en IS NULL
            WHERE pp.archivado_en IS NULL AND
            """ + ASSIGNMENT;
    }
}
