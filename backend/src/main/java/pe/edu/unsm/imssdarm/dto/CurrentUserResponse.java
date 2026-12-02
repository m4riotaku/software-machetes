package pe.edu.unsm.imssdarm.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;
import java.util.Map;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CurrentUserResponse(
    long id, String nombreUsuario, String nombres, String apellidos,
    String correo, String idiomaCodigo, String fotoReferencia, long versionFila,
    boolean administradorGlobal, List<Map<String, Object>> asignaciones,
    List<Map<String, Object>> permisos
) {}
