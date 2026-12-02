package pe.edu.unsm.imssdarm.config;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.repository.Db;
import pe.edu.unsm.imssdarm.security.CredentialVault;

import static pe.edu.unsm.imssdarm.util.Input.map;

@Component
@RequiredArgsConstructor
public class Bootstrap implements ApplicationRunner {
    private final Db db;
    private final CredentialVault vault;

    @Value("${imssdarm.bootstrap-user}")
    private String username;
    @Value("${imssdarm.bootstrap-password}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (username.isBlank() && password.isBlank()) return;
        if (!username.matches("[a-zA-Z0-9_.-]{3,80}") || password.isBlank()) {
            throw new IllegalStateException("Configure un usuario inicial válido y su contraseña.");
        }
        var existing = db.optional("SELECT id,identidad_auth FROM usuario_administrativo WHERE nombre_usuario=:name", map("name", username));
        if (existing.isPresent() && vault.get((String) existing.get().get("identidad_auth")) != null) return;
        if (db.count("SELECT COUNT(*) FROM usuario_administrativo", map()) > 0) {
            throw new IllegalStateException("La base ya tiene cuentas. Restaure el archivo original de credenciales y retire las variables de inicialización.");
        }
        long unit = db.optional("SELECT id FROM unidad_organizativa WHERE nivel=1 AND archivado_en IS NULL ORDER BY id LIMIT 1", map())
            .map(row -> Db.number(row, "id"))
            .orElseGet(() -> db.insert("unidad_organizativa", map("codigo", "DIV-PRINCIPAL", "nombre", "División principal", "nivel", 1)));
        long profile = db.optional("SELECT id FROM perfil WHERE nombre='ROOT'", map())
            .map(row -> Db.number(row, "id")).orElseGet(() -> db.insert("perfil", map("nombre", "ROOT")));
        String identity = UUID.randomUUID().toString();
        long user = db.insert("usuario_administrativo", map("identidad_auth", identity, "nombre_usuario", username,
            "nombres", "Administración", "apellidos", "IMSSDARM"));
        db.insert("usuario_asignacion_perfil", map("usuario_id", user, "perfil_id", profile, "unidad_id", unit));
        vault.assign(identity, password);
    }
}
