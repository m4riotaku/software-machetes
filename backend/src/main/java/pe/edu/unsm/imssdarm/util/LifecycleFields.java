package pe.edu.unsm.imssdarm.util;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import pe.edu.unsm.imssdarm.exception.ApiError;

import static pe.edu.unsm.imssdarm.util.Input.map;

public final class LifecycleFields {
    private LifecycleFields() {}

    public static Map<String, Object> archiveFields(String reason, boolean restore, long actor) {
        if (!restore && (reason == null || reason.isBlank())) throw ApiError.bad("Motivo obligatorio.");
        return map("archivado_en", restore ? null : LocalDateTime.now(ZoneOffset.UTC),
            "archivado_por", restore ? null : actor, "motivo_archivo", restore ? null : reason);
    }

    public static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MICROS); }
}
