package pe.edu.unsm.imssdarm.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import pe.edu.unsm.imssdarm.exception.ApiError;

@Service
public class CredentialVault {
    public record Credential(String hash, String revision) {}

    private final Path path;
    private final ObjectMapper mapper;
    private final PasswordEncoder encoder;
    private volatile Map<String, Credential> accounts;

    public CredentialVault(@Value("${imssdarm.data-dir}") String directory, ObjectMapper mapper, PasswordEncoder encoder)
            throws IOException {
        this.path = Path.of(directory).toAbsolutePath().resolve("credenciales.json");
        this.mapper = mapper;
        this.encoder = encoder;
        Files.createDirectories(path.getParent());
        this.accounts = Files.exists(path) ? Map.copyOf(mapper.readValue(path.toFile(), new TypeReference<>() {})) : Map.of();
    }

    public Credential get(String identity) { return accounts.get(identity); }

    public synchronized void assign(String identity, String password) {
        if (password.length() < 12 || password.length() > 128) {
            throw ApiError.bad("La contraseña debe tener entre 12 y 128 caracteres.");
        }
        Map<String, Credential> updated = new HashMap<>(accounts);
        updated.put(identity, new Credential(encoder.encode(password), UUID.randomUUID().toString()));
        try {
            Path temp = Files.createTempFile(path.getParent(), "credenciales-", ".tmp");
            try {
                if (Files.getFileStore(temp).supportsFileAttributeView("posix")) {
                    Files.setPosixFilePermissions(temp, PosixFilePermissions.fromString("rw-------"));
                }
                mapper.writeValue(temp.toFile(), updated);
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            accounts = Map.copyOf(updated);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudieron guardar las credenciales del servidor.", ex);
        }
    }

    public void checkCurrent(String identity, String password) {
        Credential account = get(identity);
        if (account == null || !encoder.matches(password, account.hash())) {
            throw new ApiError(400, "CLAVE_INCORRECTA", "La contraseña actual es incorrecta.");
        }
    }
}
