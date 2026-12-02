package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.security.CredentialVault;
import pe.edu.unsm.imssdarm.util.LifecycleFields;

import java.time.LocalDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.*;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {
    private static final String USER_VIEW="id,nombre_usuario,nombres,apellidos,correo,idioma_codigo,activo,archivado_en,version_fila";
    private final Db db;
    private final Access access;
    private final CredentialVault vault;
    private final OrganizationService organization;

    @Override
    public List<Map<String,Object>> users(int limit,long after) {
        access.requireRoot();
        return db.rows("SELECT "+USER_VIEW+" FROM usuario_administrativo WHERE id>:after ORDER BY id LIMIT :limit",
            map("after",after,"limit",limit(limit)));
    }

    @Transactional
    @Override
    public Map<String,Object> createUser(Map<String,Object> body) {
        allow(body,"nombre_usuario","nombres","apellidos","correo","idioma_codigo","contrasena","perfil_id","unidad_id","incluye_descendientes");
        access.requireRoot();
        String name=text(body,"nombre_usuario");
        if (!name.matches("[A-Za-z0-9_.-]{3,80}")) throw ApiError.bad("Nombre de usuario inválido.");
        var fields=pick(body,"nombres","apellidos","correo","idioma_codigo");
        var identity=UUID.randomUUID().toString();
        fields.putAll(map("nombre_usuario",name,"identidad_auth",identity));
        long id=db.insert("usuario_administrativo",fields);
        if (body.containsKey("perfil_id") || body.containsKey("unidad_id")) assign(id,pick(body,"perfil_id","unidad_id","incluye_descendientes"));
        access.audit(null,"CREAR","USUARIO",id);
        vault.assign(identity,text(body,"contrasena"));
        return db.one("SELECT "+USER_VIEW+" FROM usuario_administrativo WHERE id=:id",map("id",id));
    }

    @Transactional
    @Override
    public void reset(long id,String password) {
        access.requireRoot();
        var row=db.row("usuario_administrativo",id,true);
        if (row.get("archivado_en")!=null) throw ApiError.conflict("La cuenta está archivada.");
        access.audit(null,"RESTABLECER_CONTRASENA","USUARIO",id);
        vault.assign((String)row.get("identidad_auth"),password);
    }

    @Transactional
    @Override
    public Map<String,Object> changeUser(long id,Map<String,Object> body) {
        allow(body,"nombres","apellidos","correo","idioma_codigo","version_fila");
        access.requireRoot();
        var row=db.row("usuario_administrativo",id,true);
        requireVersion(body,row);
        var fields=pick(body,"nombres","apellidos","correo","idioma_codigo");
        fields.put("version_fila",Db.number(row,"version_fila")+1);
        db.update("usuario_administrativo",fields,"id=:id",map("id",id));
        access.audit(null,"EDITAR","USUARIO",id);
        return db.one("SELECT "+USER_VIEW+" FROM usuario_administrativo WHERE id=:id",map("id",id));
    }

    @Transactional
    @Override
    public void archiveUser(long id,Map<String,Object> body,boolean restore) {
        access.requireRoot();
        var user=db.row("usuario_administrativo",id,true);
        requireVersion(body,user);
        if (access.root(id)) throw ApiError.conflict("La cuenta raíz se administra desde el servidor.");
        var fields=LifecycleFields.archiveFields(restore?null:text(body,"motivo"),restore,access.actor());
        fields.put("version_fila",Db.number(user,"version_fila")+1);
        db.update("usuario_administrativo",fields,"id=:id",map("id",id));
        access.audit(null,restore?"RESTAURAR":"ARCHIVAR","USUARIO",id);
    }

    @Override
    public List<Map<String,Object>> assignments(long id) {
        access.requireRoot();
        return db.rows("SELECT * FROM usuario_asignacion_perfil WHERE usuario_id=:id ORDER BY id DESC",map("id",id));
    }

    @Transactional
    @Override
    public Map<String,Object> assign(long id,Map<String,Object> body) {
        allow(body,"perfil_id","unidad_id","incluye_descendientes","vigente_desde","vigente_hasta");
        access.requireRoot();
        var user=db.row("usuario_administrativo",id,true);
        if (user.get("archivado_en")!=null) throw ApiError.conflict("La cuenta está archivada.");
        long profile=id(body,"perfil_id"),unit=id(body,"unidad_id");
        validateProfile(profile);
        organization.requireActive(unit);
        var fields=pick(body,"incluye_descendientes");
        fields.putAll(map("usuario_id",id,"perfil_id",profile,"unidad_id",unit,"asignado_por",access.actor(),
            "vigente_desde",body.get("vigente_desde")==null?LifecycleFields.now():dateTime(body,"vigente_desde"),
            "vigente_hasta",body.get("vigente_hasta")==null?null:dateTime(body,"vigente_hasta")));
        long saved=db.insert("usuario_asignacion_perfil",fields);
        access.audit(unit,"ASIGNAR","USUARIO_PERFIL",saved);
        return db.row("usuario_asignacion_perfil",saved,false);
    }

    @Transactional
    @Override
    public void revoke(long user,long assignment,String reason) {
        access.requireRoot();
        var row=db.one("SELECT * FROM usuario_asignacion_perfil WHERE id=:id AND usuario_id=:user FOR UPDATE",
            map("id",assignment,"user",user));
        if (row.get("revocado_en")!=null) throw ApiError.conflict("La asignación ya fue revocada.");
        validateProfile(Db.number(row,"perfil_id"));
        db.update("usuario_asignacion_perfil",map("revocado_en",LifecycleFields.now(),"revocado_por",access.actor(),
            "motivo_revocacion",reason),"id=:id",map("id",assignment));
        access.audit(Db.number(row,"unidad_id"),"REVOCAR","USUARIO_PERFIL",assignment);
    }

    @Override
    public List<Map<String,Object>> profiles() {
        access.requireRoot();
        return db.rows("SELECT * FROM perfil ORDER BY id",map());
    }

    @Transactional
    @Override
    public Map<String,Object> profile(Long id,Map<String,Object> body) {
        allow(body,"nombre","descripcion");
        access.requireRoot();
        if ("ROOT".equalsIgnoreCase(text(body,"nombre"))) throw ApiError.bad("Nombre de perfil reservado.");
        long saved;
        if(id==null) saved=db.insert("perfil",body);
        else {
            validateProfile(id);
            db.update("perfil",body,"id=:id",map("id",id));
            saved=id;
        }
        access.audit(null,id==null?"CREAR":"EDITAR","PERFIL",saved);
        return db.row("perfil",saved,false);
    }

    @Override
    public Map<String,Object> permissions(long profile) {
        access.requireRoot();
        return map("asignados",db.rows("SELECT * FROM perfil_permiso WHERE perfil_id=:id AND archivado_en IS NULL",map("id",profile)),
            "modulos",db.rows("SELECT codigo,nombre FROM modulo WHERE archivado_en IS NULL ORDER BY codigo",map()),
            "acciones",db.rows("SELECT codigo,nombre FROM accion_permiso WHERE archivado_en IS NULL ORDER BY codigo",map()));
    }

    @Transactional
    @Override
    public void permission(long profile,String module,String action,Map<String,Object> body) {
        allow(body,"habilitado","motivo");
        access.requireRoot();
        validateProfile(profile);
        if (!(body.get("habilitado") instanceof Boolean enabled)) throw ApiError.bad("habilitado debe ser booleano.");
        var fields=map("id",profile,"module",module,"action",action);
        if (enabled) db.execute("""
            INSERT INTO perfil_permiso(perfil_id,modulo_codigo,accion) VALUES(:id,:module,:action)
            ON DUPLICATE KEY UPDATE archivado_en=NULL,archivado_por=NULL,motivo_archivo=NULL
            """,fields);
        else db.update("perfil_permiso",LifecycleFields.archiveFields(text(body,"motivo"),false,access.actor()),
            "perfil_id=:id AND modulo_codigo=:module AND accion=:action",fields);
        access.audit(null,enabled?"CONCEDER":"REVOCAR","PERMISO",profile+":"+module+":"+action);
    }

    @Transactional
    @Override
    public void archiveProfile(long profile,Map<String,Object> body,boolean restore) {
        access.requireRoot();
        var row=db.row("perfil",profile,true);
        if ("ROOT".equals(row.get("nombre"))) throw ApiError.conflict("El perfil raíz se administra desde el servidor.");
        db.update("perfil",LifecycleFields.archiveFields(restore?null:text(body,"motivo"),restore,access.actor()),"id=:id",map("id",profile));
        access.audit(null,restore?"RESTAURAR":"ARCHIVAR","PERFIL",profile);
    }

    @Override
    public List<Map<String,Object>> audit(Long unit,int limit,long before) {
        access.requireRoot();
        return db.rows("""
            SELECT id,ocurrido_en,actor_id,unidad_id,evento,entidad,registro_clave,detalle FROM auditoria_evento
            WHERE (:unit IS NULL OR unidad_id=:unit) AND (:before=0 OR id<:before) ORDER BY id DESC LIMIT :limit
            """,map("unit",unit,"before",before,"limit",limit(limit)));
    }

    private void validateProfile(long id) {
        var row=db.row("perfil",id,true);
        if ("ROOT".equals(row.get("nombre")) || row.get("archivado_en")!=null) throw ApiError.conflict("El perfil no se puede modificar o asignar.");
    }
}
