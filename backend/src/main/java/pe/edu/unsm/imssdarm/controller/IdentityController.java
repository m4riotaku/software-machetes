package pe.edu.unsm.imssdarm.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.security.Access;

/**
 * Consulta de DNI peruano (RENIEC) a través de apisperu.com, para
 * autocompletar nombres y apellidos al registrar un feligrés.
 * El token vive solo en el servidor (variable DNI_API_TOKEN) y se devuelven
 * únicamente nombres y apellidos. Cada consulta queda en la auditoría.
 */
@Slf4j
@RestController
@RequestMapping("/api/identidad")
public class IdentityController {
    private static final Duration CACHE_TTL = Duration.ofHours(24);
    private static final int CACHE_MAX = 5000;

    private record Cached(Map<String, Object> data, Instant at) {}

    private final Access access;
    private final ObjectMapper mapper;
    private final String token;
    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public IdentityController(Access access, ObjectMapper mapper,
            @Value("${imssdarm.dni-api-token:}") String token,
            @Value("${imssdarm.dni-api-url:https://dniruc.apisperu.com/api/v1}") String baseUrl) {
        this.access = access;
        this.mapper = mapper;
        this.token = token == null ? "" : token.trim();
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @GetMapping("/dni")
    public Map<String, Object> status() {
        return Map.of("habilitado", !token.isEmpty());
    }

    @GetMapping("/dni/{numero}")
    public Map<String, Object> dni(@PathVariable String numero) {
        access.some("FELIGRESES", "CREAR");
        if (token.isEmpty()) throw new ApiError(503, "DNI_NO_CONFIGURADO", "La consulta de DNI no está configurada en el servidor.");
        if (!numero.matches("\\d{8}")) throw ApiError.bad("El DNI debe tener 8 dígitos.");

        access.audit(null, "CONSULTAR", "DNI", numero);
        Cached hit = cache.get(numero);
        if (hit != null && hit.at().plus(CACHE_TTL).isAfter(Instant.now())) return hit.data();

        JsonNode body;
        try {
            var request = HttpRequest.newBuilder(URI.create(baseUrl + "/dni/" + numero + "?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8)))
                .timeout(Duration.ofSeconds(8)).header("Accept", "application/json").GET().build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new ApiError(502, "DNI_TOKEN_INVALIDO", "El servicio de DNI rechazó el token configurado.");
            }
            if (response.statusCode() >= 400) throw new ApiError(502, "DNI_NO_DISPONIBLE", "El servicio de DNI no respondió correctamente.");
            body = mapper.readTree(response.body());
        } catch (ApiError e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiError(502, "DNI_NO_DISPONIBLE", "El servicio de DNI no está disponible en este momento.");
        } catch (Exception e) {
            log.warn("Consulta DNI fallida: {}", e.getClass().getSimpleName());
            throw new ApiError(502, "DNI_NO_DISPONIBLE", "El servicio de DNI no está disponible en este momento.");
        }

        String nombres = body.path("nombres").asText("").trim();
        if ((body.has("success") && !body.path("success").asBoolean(true)) || nombres.isEmpty()) {
            String message = body.path("message").asText("");
            if (message.toLowerCase().contains("token")) {
                throw new ApiError(502, "DNI_TOKEN_INVALIDO", "El servicio de DNI rechazó el token configurado.");
            }
            throw new ApiError(404, "DNI_NO_ENCONTRADO", "No se encontró ese DNI en RENIEC.");
        }
        Map<String, Object> data = Map.of(
            "dni", numero,
            "nombres", nombres,
            "apellido_paterno", body.path("apellidoPaterno").asText("").trim(),
            "apellido_materno", body.path("apellidoMaterno").asText("").trim());
        if (cache.size() >= CACHE_MAX) cache.clear();
        cache.put(numero, new Cached(data, Instant.now()));
        return data;
    }
}
