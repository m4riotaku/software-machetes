package pe.edu.unsm.imssdarm.handlerException;

import jakarta.validation.ConstraintViolationException;
import java.sql.SQLException;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.unsm.imssdarm.exception.ApiError;

@Slf4j
@RestControllerAdvice
public class ErrorHandler {
    @ExceptionHandler(ApiError.class)
    public ResponseEntity<?> api(ApiError ex) { return error(ex.getStatus(), ex.getCode(), ex.getMessage()); }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> integrity(DataIntegrityViolationException ex) {
        Throwable cause = ex.getMostSpecificCause();
        int code = cause instanceof SQLException sql ? sql.getErrorCode() : -1;
        return switch (code) {
            case 1062 -> error(409, "DUPLICADO", "Ya existe un registro con los mismos datos únicos.");
            case 1451, 1452 -> error(409, "REFERENCIA_INVALIDA", "Hay registros dependientes o la referencia no cumple el estado requerido.");
            default -> error(422, "REGLA_DE_DATOS", "Revise los campos obligatorios, sus formatos y las reglas de negocio.");
        };
    }

    @ExceptionHandler(TransientDataAccessException.class)
    public ResponseEntity<?> temporary() {
        return error(409, "OPERACION_CONCURRENTE", "Otro cambio se está guardando. Consulte el estado e inténtelo nuevamente.");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        MethodArgumentNotValidException.class, ConstraintViolationException.class, MissingServletRequestPartException.class,
        org.springframework.web.bind.MissingServletRequestParameterException.class})
    public ResponseEntity<?> badRequest() { return error(400, "SOLICITUD_INVALIDA", "Revise el formato de la solicitud."); }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> fileSize() { return error(413, "ARCHIVO_GRANDE", "El tamaño máximo es 5 MB."); }

    @ExceptionHandler({org.springframework.web.servlet.resource.NoResourceFoundException.class,
        org.springframework.dao.EmptyResultDataAccessException.class})
    public ResponseEntity<?> notFound() { return error(404, "NO_ENCONTRADO", "Recurso no encontrado."); }

    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<?> unsupportedMethod() { return error(405, "METODO_NO_DISPONIBLE", "Método HTTP no disponible."); }

    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<?> unsupportedMedia() { return error(415, "FORMATO_NO_ADMITIDO", "Tipo de contenido no admitido."); }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> status(ResponseStatusException ex) {
        return error(ex.getStatusCode().value(), "SOLICITUD_INVALIDA", "La operación solicitada no está disponible.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> unexpected(Exception ex) {
        log.error("Error de aplicación ({})", ex.getClass().getSimpleName());
        log.debug("Diagnóstico de la operación", ex);
        return error(500, "ERROR_INTERNO", "La operación no pudo completarse.");
    }

    private ResponseEntity<?> error(int status, String code, String message) {
        return ResponseEntity.status(status).body(Map.of("codigo", code, "mensaje", message));
    }
}
