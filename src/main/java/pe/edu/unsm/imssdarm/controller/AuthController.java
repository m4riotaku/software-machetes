package pe.edu.unsm.imssdarm.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import pe.edu.unsm.imssdarm.dto.CurrentUserResponse;
import pe.edu.unsm.imssdarm.service.AuthService;

import static pe.edu.unsm.imssdarm.util.Input.map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService service;

    @GetMapping("/salud")
    public Map<String, Object> health() {
        service.checkHealth();
        return map("estado", "ok");
    }

    @GetMapping("/auth/csrf")
    public Map<String, Object> csrf(CsrfToken token) {
        return map("token", token.getToken(), "header", token.getHeaderName(), "parametro", token.getParameterName());
    }

    @GetMapping("/auth/yo")
    public CurrentUserResponse me() { return service.me(); }

    @PatchMapping("/auth/yo")
    public CurrentUserResponse edit(@RequestBody Map<String, Object> body) { return service.edit(body); }

    @PostMapping("/auth/contrasena")
    public ResponseEntity<Void> password(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        service.changePassword(body);
        request.getSession(false).invalidate();
        return ResponseEntity.noContent().build();
    }
}
