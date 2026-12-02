package pe.edu.unsm.imssdarm.service.impl;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.dto.CurrentUserResponse;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.mapper.UserProfileMapper;
import pe.edu.unsm.imssdarm.repository.AuthRepository;
import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.security.CredentialVault;
import pe.edu.unsm.imssdarm.service.AuthService;

import static pe.edu.unsm.imssdarm.util.Input.*;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final Access access;
    private final AuthRepository repository;
    private final CredentialVault vault;
    private final UserProfileMapper mapper;

    @Override
    public void checkHealth() { repository.checkConnection(); }

    @Override
    public CurrentUserResponse me() {
        long actor = access.actor();
        return mapper.toResponse(repository.findUser(actor), access.root(actor),
            repository.assignments(actor), repository.permissions(actor));
    }

    @Override
    @Transactional
    public CurrentUserResponse edit(Map<String, Object> body) {
        allow(body, "nombres", "apellidos", "correo", "idioma_codigo", "foto_referencia", "version_fila");
        long actor = access.actor();
        long version = integer(body, "version_fila");
        var fields = pick(body, "nombres", "apellidos", "correo", "idioma_codigo", "foto_referencia");
        fields.put("version_fila", version + 1);
        if (!repository.updateUser(actor, version, fields)) {
            throw ApiError.conflict("El perfil cambió. Vuelva a consultarlo.");
        }
        access.audit(null, "EDITAR", "USUARIO", actor);
        return me();
    }

    @Override
    public void changePassword(Map<String, Object> body) {
        allow(body, "actual", "nueva");
        var actor = access.principal();
        vault.checkCurrent(actor.getIdentity(), text(body, "actual"));
        access.audit(null, "CAMBIAR_CONTRASENA", "USUARIO", actor.getId());
        vault.assign(actor.getIdentity(), text(body, "nueva"));
    }
}
