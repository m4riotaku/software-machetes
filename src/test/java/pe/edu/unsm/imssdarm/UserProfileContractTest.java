package pe.edu.unsm.imssdarm;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import pe.edu.unsm.imssdarm.mapper.UserProfileMapper;
import pe.edu.unsm.imssdarm.model.AdministrativeUser;

import static org.junit.jupiter.api.Assertions.*;
import static pe.edu.unsm.imssdarm.util.Input.map;

class UserProfileContractTest {
    @Test
    void profileKeepsTheExistingJsonContractWithoutPrivateCredentials() throws Exception {
        var row = map("id", 7L, "nombre_usuario", "administrador", "nombres", "Ana",
            "apellidos", "Rojas", "correo", null, "idioma_codigo", "ES",
            "foto_referencia", null, "version_fila", 2L, "identidad_auth", "private-identity");
        var mapper = new UserProfileMapper();
        var response = mapper.toResponse(mapper.fromRow(row), true,
            List.of(map("unidad_id", 1L)), List.of());
        var json = new ObjectMapper().valueToTree(response);
        assertEquals(11, json.size());
        assertEquals("administrador", json.get("nombre_usuario").asText());
        assertEquals(2, json.get("version_fila").asLong());
        assertTrue(json.get("administrador_global").asBoolean());
        assertTrue(json.get("correo").isNull());
        assertTrue(json.get("foto_referencia").isNull());
        assertEquals(1, json.get("asignaciones").get(0).get("unidad_id").asLong());
        assertTrue(json.get("permisos").isArray());
        assertFalse(json.has("identidad_auth"));
        assertFalse(json.has("nombreUsuario"));
    }
}
