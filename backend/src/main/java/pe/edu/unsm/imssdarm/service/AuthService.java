package pe.edu.unsm.imssdarm.service;

import java.util.Map;
import pe.edu.unsm.imssdarm.dto.CurrentUserResponse;

public interface AuthService {
    void checkHealth();
    CurrentUserResponse me();
    CurrentUserResponse edit(Map<String, Object> body);
    void changePassword(Map<String, Object> body);
}
