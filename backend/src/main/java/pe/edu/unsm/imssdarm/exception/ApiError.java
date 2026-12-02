package pe.edu.unsm.imssdarm.exception;

import lombok.Getter;

@Getter
public final class ApiError extends RuntimeException {
    private final int status;
    private final String code;

    public ApiError(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiError bad(String message) { return new ApiError(400, "SOLICITUD_INVALIDA", message); }
    public static ApiError missing(String message) { return new ApiError(404, "NO_ENCONTRADO", message); }
    public static ApiError conflict(String message) { return new ApiError(409, "CONFLICTO", message); }
    public static ApiError denied() { return new ApiError(403, "ACCESO_DENEGADO", "Permiso o jurisdicción insuficiente."); }
}
