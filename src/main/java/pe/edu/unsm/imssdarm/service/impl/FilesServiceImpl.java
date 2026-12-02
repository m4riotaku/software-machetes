package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.dto.Download;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.map;

@Service
public class FilesServiceImpl implements FilesService {
    private final Db db;
    private final Path directory;

    public FilesServiceImpl(Db db,@Value("${imssdarm.data-dir}") String directory) throws IOException {
        this.db=db;
        this.directory=Path.of(directory).toAbsolutePath().resolve("adjuntos");
        Files.createDirectories(this.directory);
        if (Files.getFileStore(this.directory).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(this.directory, PosixFilePermissions.fromString("rwx------"));
        }
    }

    @Override
    public long save(long unit,long actor,String filename,String mime,byte[] bytes) {
        String key=UUID.randomUUID().toString();
        Path path=path(key);
        try {
            Files.write(path,bytes,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCompletion(int status) {
                        if (status!=STATUS_COMMITTED) delete(path);
                    }
                });
            }
            return db.insert("archivo",map("unidad_id",unit,"clave_objeto",key,"nombre_original",filename,
                "tipo_mime",mime,"bytes",bytes.length,"sha256",MessageDigest.getInstance("SHA-256").digest(bytes),"registrado_por",actor));
        } catch (IOException | NoSuchAlgorithmException ex) {
            delete(path);
            throw new IllegalStateException("No se pudo almacenar el archivo.",ex);
        } catch (RuntimeException ex) {
            delete(path);
            throw ex;
        }
    }

    @Override
    public Download download(long id) {
        var metadata=db.one("SELECT * FROM archivo WHERE id=:id AND archivado_en IS NULL",map("id",id));
        Path file=path((String)metadata.get("clave_objeto"));
        if (!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)) throw ApiError.missing("El archivo no está disponible.");
        return new Download((String)metadata.get("nombre_original"),(String)metadata.get("tipo_mime"),new FileSystemResource(file));
    }

    private Path path(String key) {
        if (!key.matches("[0-9a-f-]{36}")) throw ApiError.missing("Referencia de archivo no disponible.");
        return directory.resolve(key);
    }

    private void delete(Path path) {
        try { Files.deleteIfExists(path); }
        catch (IOException ex) { throw new IllegalStateException("No se pudo limpiar el archivo temporal.",ex); }
    }
}
