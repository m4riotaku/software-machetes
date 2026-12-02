package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.util.LifecycleFields;

import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.*;

@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {
    private static final String[] UNIT = {"codigo", "nombre", "descripcion", "tipo_nivel_cuatro"};
    private static final String[] CHURCH = {"direccion", "departamento", "provincia", "distrito", "zona_misionera"};
    private final Db db;
    private final Access access;
    private final CatalogService catalog;

    @Override
    public List<Map<String,Object>> list(Integer level, int limit, long after) {
        access.some("ORGANIZACION", "VER");
        var scope = access.scope("ORGANIZACION", "VER", "u.id");
        var params = scope.bindings();
        params.putAll(map("level", level, "after", after, "limit", limit(limit)));
        return db.rows(scope.cte() + """
            SELECT u.*,i.activa,i.fecha_baja,i.direccion,i.distrito
            FROM unidad_organizativa u LEFT JOIN iglesia i ON i.id=u.id
            WHERE u.id>:after AND (:level IS NULL OR u.nivel=:level) AND
            """ + scope.clause() + " ORDER BY u.id LIMIT :limit", params);
    }

    @Override
    public Map<String,Object> read(long id) {
        access.require("ORGANIZACION", "VER", id);
        var row = db.row("unidad_organizativa", id, false);
        row.put("iglesia", db.optional("SELECT * FROM iglesia WHERE id=:id", map("id", id)).orElse(null));
        row.put("traducciones", db.rows("SELECT * FROM unidad_traduccion WHERE unidad_id=:id AND archivado_en IS NULL", map("id", id)));
        row.put("configuracion", db.optional("SELECT * FROM configuracion_unidad WHERE unidad_id=:id", map("id", id)).orElse(null));
        return row;
    }

    @Override
    public Map<String,Object> history(long id,int limit,long before) {
        access.require("ORGANIZACION","VER",id);
        var values=map("id",id,"limit",limit(limit),"before",before);
        return map("dependencias",db.rows("""
            SELECT d.*,u.nombre AS unidad_superior FROM unidad_dependencia d
            JOIN unidad_organizativa u ON u.id=d.padre_id WHERE d.unidad_id=:id
            ORDER BY d.vigente_desde DESC
            """,values),"cambios",db.rows("""
            SELECT id,ocurrido_en,actor_id,evento,
                JSON_UNQUOTE(JSON_EXTRACT(detalle,'$.motivo')) AS motivo,
                NULLIF(JSON_UNQUOTE(JSON_EXTRACT(detalle,'$.fecha_baja')),'null') AS fecha_baja
            FROM auditoria_evento WHERE unidad_id=:id AND entidad='UNIDAD'
            AND (:before=0 OR id<:before) ORDER BY id DESC LIMIT :limit
            """,values));
    }

    @Transactional
    @Override
    public Map<String,Object> create(Map<String,Object> body) {
        allow(body, "codigo","nombre","descripcion","tipo_nivel_cuatro","nivel","padre_id","pais_codigo",
            "direccion","departamento","provincia","distrito","zona_misionera");
        long level = id(body,"nivel");
        Long parent = body.get("padre_id") != null ? id(body,"padre_id") : null;
        if (level < 1 || level > 5 || ((level == 1) != (parent == null))) throw ApiError.bad("Nivel o unidad superior incorrectos.");
        long actor = access.actor();
        if (parent == null) access.requireRoot();
        else {
            access.require("ORGANIZACION", "CREAR", parent);
            db.row("unidad_organizativa", parent,true);
            requireActive(parent);
        }
        if (level == 2) catalog.active("pais","codigo_iso2",text(body,"pais_codigo"));
        var fields = pick(body, UNIT);
        fields.putAll(pick(body, "nivel", "padre_id", "pais_codigo"));
        long id = db.insert("unidad_organizativa", fields);
        if (parent != null) dependency(id, level, parent, "Registro inicial", actor, LifecycleFields.now());
        if (level == 5) {
            var church = pick(body, CHURCH);
            church.putAll(map("id", id, "creada_por", actor));
            db.put("iglesia", church);
        }
        access.audit(id, "CREAR", "UNIDAD", id);
        return map("id", id, "version_fila", 0);
    }

    @Transactional
    @Override
    public Map<String,Object> edit(long id, Map<String,Object> body) {
        allow(body,"codigo","nombre","descripcion","tipo_nivel_cuatro","version_fila",
            "direccion","departamento","provincia","distrito","zona_misionera");
        access.require("ORGANIZACION", "EDITAR", id);
        var unit = db.row("unidad_organizativa", id,true);
        requireVersion(body, unit);
        var fields = pick(body, UNIT);
        fields.put("version_fila", Db.number(unit,"version_fila") + 1);
        db.update("unidad_organizativa", fields, "id=:id", map("id", id));
        var church = pick(body, CHURCH);
        if (!church.isEmpty()) {
            var existing = db.row("iglesia", id, true);
            church.put("version_fila", Db.number(existing,"version_fila")+1);
            db.update("iglesia", church, "id=:id", map("id",id));
        }
        access.audit(id, "EDITAR", "UNIDAD", id);
        return map("id",id,"version_fila",fields.get("version_fila"));
    }

    @Transactional
    @Override
    public Map<String,Object> move(long id, Map<String,Object> body) {
        allow(body,"padre_id","motivo","version_fila");
        long parent = id(body,"padre_id");
        access.require("ORGANIZACION","EDITAR",id);
        access.require("ORGANIZACION","EDITAR",parent);
        db.rows("SELECT id FROM unidad_organizativa WHERE id IN (:ids) ORDER BY id FOR UPDATE", map("ids",List.of(id,parent)));
        var unit = db.row("unidad_organizativa",id,true);
        requireActive(id);
        requireActive(parent);
        requireVersion(body,unit);
        long level = Db.number(unit,"nivel");
        if (level == 1 || Objects.equals(unit.get("padre_id"), parent)) throw ApiError.bad("Indique un superior diferente del nivel correspondiente.");
        var instant = LifecycleFields.now();
        db.execute("UPDATE unidad_dependencia SET vigente_hasta=:now WHERE unidad_id=:id AND abierto=1",map("now",instant,"id",id));
        dependency(id,level,parent,text(body,"motivo"),access.actor(),instant);
        db.update("unidad_organizativa",map("padre_id",parent,"version_fila",Db.number(unit,"version_fila")+1),"id=:id",map("id",id));
        access.audit(id,"MOVER","UNIDAD",id);
        return map("id",id,"padre_id",parent,"version_fila",Db.number(unit,"version_fila")+1);
    }

    @Transactional
    @Override
    public Map<String,Object> archive(long id, Map<String,Object> body, boolean restore) {
        access.require("ORGANIZACION",restore ? "RESTAURAR" : "ARCHIVAR",id);
        var unit = db.row("unidad_organizativa",id,true);
        long actor = access.actor();
        String reason = text(body,"motivo");
        if (Db.number(unit,"nivel") == 5) {
            var church = db.row("iglesia",id,true);
            requireVersion(body,church);
            if (restore && !access.activeTree(id)) throw ApiError.conflict("La unidad superior está archivada.");
            if (restore == (church.get("fecha_baja") == null)) throw ApiError.conflict("La iglesia ya está en ese estado.");
            var fields = map("fecha_baja",restore ? null : date(body,"fecha_baja"),
                "motivo_baja",restore ? null : reason, "baja_por",restore ? null : actor,
                "baja_registrada_en",restore ? null : LifecycleFields.now(),"version_fila",Db.number(church,"version_fila")+1);
            db.update("iglesia",fields,"id=:id",map("id",id));
        } else {
            requireVersion(body,unit);
            if (Db.number(unit,"nivel")==1 && access.root(actor)) throw ApiError.conflict("La división raíz requiere gestión administrativa asistida.");
            if (!restore && db.count("""
                SELECT COUNT(*) FROM unidad_organizativa u LEFT JOIN iglesia i ON i.id=u.id
                WHERE u.padre_id=:id AND u.archivado_en IS NULL AND (i.id IS NULL OR i.activa=1)
                """,map("id",id))>0) throw ApiError.conflict("La unidad tiene dependencias activas.");
            if (restore && unit.get("padre_id") != null && !access.activeTree(Db.number(unit,"padre_id"))) {
                throw ApiError.conflict("La unidad superior está archivada.");
            }
            var fields = LifecycleFields.archiveFields(reason,restore,actor);
            fields.put("version_fila",Db.number(unit,"version_fila")+1);
            db.update("unidad_organizativa",fields,"id=:id",map("id",id));
        }
        String operation = restore ? "RESTAURAR" : "ARCHIVAR";
        db.execute("""
            INSERT INTO auditoria_evento(actor_id,unidad_id,evento,entidad,registro_clave,detalle)
            VALUES(:actor,:id,:event,'UNIDAD',:key,JSON_OBJECT('motivo',:reason,'fecha_baja',:date))
            """,map("actor",actor,"id",id,"event",operation,"key",Long.toString(id),
                "reason",reason,"date",Db.number(unit,"nivel")==5 && !restore ? text(body,"fecha_baja") : null));
        return map("id",id,"activo",restore);
    }

    @Transactional
    @Override
    public void translation(long id, String language, Map<String,Object> body) {
        allow(body,"nombre","descripcion");
        access.require("ORGANIZACION","EDITAR",id);
        catalog.active("idioma","codigo",language);
        db.execute("""
            INSERT INTO unidad_traduccion (unidad_id,idioma_codigo,nombre,descripcion) VALUES (:id,:lang,:name,:descr)
            ON DUPLICATE KEY UPDATE nombre=:name,descripcion=:descr,archivado_en=NULL,archivado_por=NULL,motivo_archivo=NULL
            """,map("id",id,"lang",language,"name",text(body,"nombre"),"descr",optionalText(body,"descripcion")));
        access.audit(id,"EDITAR","UNIDAD_TRADUCCION",id+":"+language);
    }

    @Transactional
    @Override
    public void preferences(long id, Map<String,Object> body) {
        allow(body,"zona_horaria_iana","idioma_codigo","moneda_codigo");
        access.require("ORGANIZACION","EDITAR",id);
        String zone = optionalText(body,"zona_horaria_iana");
        if (zone != null && !ZoneId.getAvailableZoneIds().contains(zone)) throw ApiError.bad("Zona horaria IANA inválida.");
        for (var key : List.of("idioma_codigo","moneda_codigo")) if (body.get(key) != null) {
            catalog.active(key.startsWith("idioma") ? "idioma":"moneda",key.startsWith("idioma") ? "codigo":"codigo_iso3",text(body,key));
        }
        db.execute("""
            INSERT INTO configuracion_unidad (unidad_id,zona_horaria_iana,idioma_codigo,moneda_codigo,actualizado_por)
            VALUES (:id,:zone,:lang,:currency,:actor)
            ON DUPLICATE KEY UPDATE zona_horaria_iana=:zone,idioma_codigo=:lang,moneda_codigo=:currency,actualizado_por=:actor
            """,map("id",id,"zone",zone,"lang",body.get("idioma_codigo"),"currency",body.get("moneda_codigo"),"actor",access.actor()));
        access.audit(id,"EDITAR","CONFIGURACION_UNIDAD",id);
    }

    @Override
    public void requireActive(long id) {
        var unit = db.row("unidad_organizativa", id,false);
        if (!access.activeTree(id) || (Db.number(unit,"nivel")==5 &&
                db.count("SELECT COUNT(*) FROM iglesia WHERE id=:id AND activa=1",map("id",id))!=1)) {
            throw ApiError.conflict("La unidad o alguna dependencia superior está inactiva.");
        }
    }

    private void dependency(long id,long level,long parent,String reason,long actor,LocalDateTime instant) {
        db.insert("unidad_dependencia",map("unidad_id",id,"nivel",level,"padre_id",parent,
            "vigente_desde",instant,"motivo",reason,"registrado_por",actor));
    }
}
