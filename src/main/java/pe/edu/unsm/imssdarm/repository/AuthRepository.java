package pe.edu.unsm.imssdarm.repository;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import pe.edu.unsm.imssdarm.mapper.UserProfileMapper;
import pe.edu.unsm.imssdarm.model.AdministrativeUser;

import static pe.edu.unsm.imssdarm.util.Input.map;

@Repository
@RequiredArgsConstructor
public class AuthRepository {
    private final Db db;
    private final UserProfileMapper mapper;

    public void checkConnection() { db.count("SELECT 1", map()); }

    public AdministrativeUser findUser(long actor) {
        return mapper.fromRow(db.one("""
            SELECT id,nombre_usuario,nombres,apellidos,correo,idioma_codigo,foto_referencia,version_fila
            FROM usuario_administrativo WHERE id=:id
            """, map("id", actor)));
    }

    public List<Map<String, Object>> assignments(long actor) {
        return db.rows("""
            SELECT a.id,a.unidad_id,u.nombre AS unidad,a.incluye_descendientes,a.perfil_id,p.nombre AS perfil
            FROM usuario_asignacion_perfil a JOIN perfil p ON p.id=a.perfil_id
            JOIN unidad_organizativa u ON u.id=a.unidad_id
            WHERE a.usuario_id=:id AND a.revocado_en IS NULL AND p.archivado_en IS NULL
            AND u.archivado_en IS NULL AND a.vigente_desde<=UTC_TIMESTAMP(6)
            AND (a.vigente_hasta IS NULL OR a.vigente_hasta>UTC_TIMESTAMP(6))
            """, map("id", actor));
    }

    public List<Map<String, Object>> permissions(long actor) {
        return db.rows("""
            SELECT DISTINCT a.unidad_id,a.perfil_id,pp.modulo_codigo,pp.accion
            FROM usuario_asignacion_perfil a JOIN perfil p ON p.id=a.perfil_id AND p.archivado_en IS NULL
            JOIN unidad_organizativa u ON u.id=a.unidad_id AND u.archivado_en IS NULL
            JOIN perfil_permiso pp ON pp.perfil_id=a.perfil_id AND pp.archivado_en IS NULL
            JOIN modulo m ON m.codigo=pp.modulo_codigo AND m.archivado_en IS NULL
            JOIN accion_permiso ap ON ap.codigo=pp.accion AND ap.archivado_en IS NULL
            WHERE a.usuario_id=:id AND a.revocado_en IS NULL AND a.vigente_desde<=UTC_TIMESTAMP(6)
            AND (a.vigente_hasta IS NULL OR a.vigente_hasta>UTC_TIMESTAMP(6))
            """, map("id", actor));
    }

    public boolean updateUser(long actor, long version, Map<String, Object> fields) {
        return db.update("usuario_administrativo", fields, "id=:id AND version_fila=:prev",
            map("id", actor, "prev", version)) == 1;
    }
}
