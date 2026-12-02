package pe.edu.unsm.imssdarm.mapper;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import pe.edu.unsm.imssdarm.dto.CurrentUserResponse;
import pe.edu.unsm.imssdarm.model.AdministrativeUser;
import pe.edu.unsm.imssdarm.repository.Db;

@Component
public class UserProfileMapper {
    public AdministrativeUser fromRow(Map<String, Object> row) {
        return new AdministrativeUser(Db.number(row, "id"), (String) row.get("nombre_usuario"),
            (String) row.get("nombres"), (String) row.get("apellidos"), (String) row.get("correo"),
            (String) row.get("idioma_codigo"), (String) row.get("foto_referencia"), Db.number(row, "version_fila"));
    }

    public CurrentUserResponse toResponse(AdministrativeUser user, boolean root,
            List<Map<String, Object>> assignments, List<Map<String, Object>> permissions) {
        return new CurrentUserResponse(user.id(), user.nombreUsuario(), user.nombres(), user.apellidos(),
            user.correo(), user.idiomaCodigo(), user.fotoReferencia(), user.versionFila(), root,
            assignments, permissions);
    }
}
