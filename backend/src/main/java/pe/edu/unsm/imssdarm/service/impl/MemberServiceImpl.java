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
public class MemberServiceImpl implements MemberService {
    private record Curriculum(String table,String... fields) {}
    private static final Map<String,Curriculum> CURRICULUM = Map.of(
        "familiares",new Curriculum("familiar_feligres","parentesco","nombres_completos","fecha_nacimiento","lugar_nacimiento"),
        "estudios",new Curriculum("estudio_feligres","institucion","nivel_estudio","profesion_especialidad","estado","anio_inicio","anio_fin"),
        "experiencias",new Curriculum("experiencia_laboral_feligres","institucion","cargo_desempenado","sector","anio_inicio","anio_fin"),
        "capacitaciones",new Curriculum("capacitacion_feligres","nombre","organizador","fecha_capacitacion","horas"));
    private static final String[] PROFILE = {"nombres","apellido_paterno","apellido_materno","tipo_documento","numero_documento",
        "pais_documento_codigo","pais_origen_codigo","fecha_nacimiento","telefono","direccion","correo",
        "menor_al_registro","apoderado_nombre","apoderado_documento"};
    private static final String CONDITION = "IF(b.feligres_id IS NULL,'ESCUELA_SABATICA','BAUTIZADO')";
    private final Db db;
    private final Access access;
    private final CatalogService catalog;
    private final OrganizationService organization;

    @Override
    public List<Map<String,Object>> list(Long church,String search,String situation,String condition,int limit,long after) {
        access.some("FELIGRESES","VER");
        if (situation != null) choice(map("situacion",situation),"situacion","ALTA","BAJA");
        if (condition != null) choice(map("condicion",condition),"condicion","BAUTIZADO","ESCUELA_SABATICA");
        var scope = access.scope("FELIGRESES","VER","f.iglesia_id");
        var params = scope.bindings();
        // Un número se busca por prefijo del documento (usa el índice); un texto, por nombre.
        String term = search == null || search.isBlank() ? null : search.strip();
        boolean byDocument = term != null && term.matches("[0-9A-Za-z-]+") && term.matches(".*[0-9].*");
        params.putAll(map("church",church,"search",term == null || byDocument ? null : "%"+term+"%",
            "document",byDocument ? term.toUpperCase(java.util.Locale.ROOT)+"%" : null,
            "situation",situation,"condition",condition,"limit",limit(limit),"after",after));
        return db.rows(scope.cte() + """
            SELECT f.id,f.nombres,f.apellido_paterno,f.apellido_materno,f.tipo_documento,f.numero_documento,
                   f.iglesia_id,u.nombre AS iglesia,f.situacion,f.version_fila,
            """ + CONDITION + """
             AS condicion FROM feligres f JOIN unidad_organizativa u ON u.id=f.iglesia_id
            LEFT JOIN bautismo b ON b.feligres_id=f.id
            WHERE f.id>:after AND (:church IS NULL OR f.iglesia_id=:church)
            AND (:situation IS NULL OR f.situacion=:situation)
            AND (:document IS NULL OR f.numero_documento LIKE :document)
            AND (:search IS NULL OR CONCAT_WS(' ',f.nombres,f.apellido_paterno,f.apellido_materno) LIKE :search)
            AND (:condition IS NULL OR
            """ + CONDITION + "=:condition) AND " + scope.clause() + " ORDER BY f.id LIMIT :limit",params);
    }

    @Override
    public Map<String,Object> read(long id) {
        var row = member(id,"VER",false);
        var baptism = db.optional("SELECT * FROM bautismo WHERE feligres_id=:id",map("id",id)).orElse(null);
        row.put("bautismo",baptism);
        row.put("condicion",baptism == null ? "ESCUELA_SABATICA":"BAUTIZADO");
        return row;
    }

    @Transactional
    @Override
    public Map<String,Object> create(Map<String,Object> body) {
        allow(body,concat(PROFILE,"iglesia_id","fecha_ingreso"));
        long church = id(body,"iglesia_id");
        access.require("FELIGRESES","CREAR",church);
        db.row("iglesia",church,true);
        organization.requireActive(church);
        long actor = access.actor();
        LocalDate admission = date(body,"fecha_ingreso");
        if (admission.isAfter(LocalDate.now(ZoneOffset.UTC))) throw ApiError.bad("La fecha de ingreso no puede ser futura.");
        var fields = profile(body);
        text(fields,"nombres");
        text(fields,"apellido_paterno");
        text(fields,"numero_documento");
        text(fields,"tipo_documento");
        text(fields,"pais_documento_codigo");
        text(fields,"pais_origen_codigo");
        fields.putAll(map("iglesia_id",church,"iglesia_ingreso_id",church,
            "fecha_ingreso",admission,"registrado_por",actor));
        long id = db.insert("feligres",fields);
        db.insert("feligres_afiliacion",map("feligres_id",id,"iglesia_id",church,"vigente_desde",admission.atStartOfDay(),
            "motivo","Ingreso inicial","registrado_por",actor));
        access.audit(church,"CREAR","FELIGRES",id);
        return map("id",id,"version_fila",0,"situacion","ALTA","condicion","ESCUELA_SABATICA");
    }

    @Transactional
    @Override
    public Map<String,Object> edit(long id,Map<String,Object> body) {
        allow(body,concat(PROFILE,"version_fila"));
        var row = member(id,"EDITAR",true);
        requireVersion(body,row);
        var fields = profile(body);
        fields.put("version_fila",Db.number(row,"version_fila")+1);
        db.update("feligres",fields,"id=:id",map("id",id));
        access.audit(Db.number(row,"iglesia_id"),"EDITAR","FELIGRES",id);
        return map("id",id,"version_fila",fields.get("version_fila"));
    }

    @Transactional
    @Override
    public Map<String,Object> situation(long id,Map<String,Object> body) {
        allow(body,"situacion","fecha_movimiento","motivo","motivo_codigo","observaciones","version_fila");
        var row = member(id,"EDITAR",true);
        requireVersion(body,row);
        long church = Db.number(row,"iglesia_id");
        String old = (String) row.get("situacion");
        String next = choice(body,"situacion","ALTA","BAJA");
        if (old.equals(next)) throw ApiError.conflict("La ficha ya está en esa situación.");
        if (next.equals("ALTA")) organization.requireActive(church);
        LocalDate date = date(body,"fecha_movimiento");
        if (date.isBefore((LocalDate)row.get("fecha_ingreso")) || date.isAfter(LocalDate.now(ZoneOffset.UTC)) ||
                db.count("SELECT COUNT(*) FROM movimiento_situacion_feligres WHERE feligres_id=:id AND fecha_movimiento>:date",
                    map("id",id,"date",date))>0) throw ApiError.bad("Fecha incompatible con el historial.");
        db.update("feligres",map("situacion",next,"version_fila",Db.number(row,"version_fila")+1),"id=:id",map("id",id));
        var fields = pick(body,"motivo_codigo","observaciones");
        fields.putAll(map("feligres_id",id,"iglesia_id",church,"situacion_anterior",old,"situacion_nueva",next,
            "fecha_movimiento",date,"motivo",text(body,"motivo"),"registrado_por",access.actor()));
        long move = db.insert("movimiento_situacion_feligres",fields);
        access.audit(church,"SITUACION","FELIGRES",id);
        return map("id",move,"situacion",next,"version_fila",Db.number(row,"version_fila")+1);
    }

    @Transactional
    @Override
    public Map<String,Object> baptize(long id,Map<String,Object> body) {
        allow(body,"fecha_bautismo","ministro_id","vigencia_ministro_id","iglesia_bautismo_id","lugar_bautismo","observaciones");
        var member = member(id,"EDITAR",true);
        long church = Db.number(member,"iglesia_id");
        var day = date(body,"fecha_bautismo");
        if (day.isAfter(LocalDate.now(ZoneOffset.UTC)) || (member.get("fecha_nacimiento") instanceof LocalDate birth && day.isBefore(birth))) {
            throw ApiError.bad("Fecha de bautismo inválida.");
        }
        long minister = id(body,"ministro_id");
        var ministerRow = db.row("ministro",minister,true);
        catalog.active("ministro","id",minister);
        Long term = body.get("vigencia_ministro_id") == null ? null : id(body,"vigencia_ministro_id");
        String origin = (String) ministerRow.get("origen");
        if ("INTERNO".equals(origin) && term == null) {
            term = db.optional("""
                SELECT id FROM vigencia_ministro WHERE ministro_id=:id AND archivado_en IS NULL
                AND fecha_desde<=:day AND (fecha_hasta IS NULL OR fecha_hasta>=:day)
                """,map("id",minister,"day",day)).map(x->Db.number(x,"id"))
                    .orElseThrow(() -> ApiError.conflict("El ministro no tiene vigencia en la fecha de bautismo."));
        }
        if (term != null && db.count("""
            SELECT COUNT(*) FROM vigencia_ministro WHERE id=:term AND ministro_id=:id AND archivado_en IS NULL
            AND fecha_desde<=:day AND (fecha_hasta IS NULL OR fecha_hasta>=:day)
            """,map("term",term,"id",minister,"day",day))!=1) throw ApiError.bad("Vigencia ministerial inválida.");
        var fields = pick(body,"iglesia_bautismo_id","lugar_bautismo","observaciones");
        fields.putAll(map("feligres_id",id,"fecha_bautismo",day,"ministro_id",minister,
            "ministro_origen",origin,"vigencia_ministro_id",term,"registrado_por",access.actor()));
        db.put("bautismo",fields);
        db.execute("UPDATE feligres SET version_fila=version_fila+1 WHERE id=:id",map("id",id));
        access.audit(church,"REGISTRAR","BAUTISMO",id);
        return map("feligres_id",id,"condicion","BAUTIZADO");
    }

    @Override
    public Map<String,Object> history(long id) {
        member(id,"VER",false);
        return map(
            "situaciones",db.rows("SELECT * FROM movimiento_situacion_feligres WHERE feligres_id=:id ORDER BY fecha_movimiento DESC,id DESC",map("id",id)),
            "afiliaciones",db.rows("SELECT * FROM feligres_afiliacion WHERE feligres_id=:id ORDER BY vigente_desde DESC",map("id",id)),
            "traslados",db.rows("""
                SELECT t.* FROM traslado t JOIN traslado_feligres d ON d.traslado_id=t.id
                WHERE d.feligres_id=:id ORDER BY t.id DESC
                """,map("id",id)));
    }

    @Override
    public List<Map<String,Object>> curriculum(long id,String type,boolean archives) {
        member(id,"VER",false);
        if (archives) member(id,"EDITAR",false);
        var kind = kind(type);
        return db.rows("SELECT * FROM "+kind.table+" WHERE feligres_id=:id"+
            (archives ? "" : " AND archivado_en IS NULL")+" ORDER BY id",map("id",id));
    }

    @Transactional
    @Override
    public Map<String,Object> curriculumSave(long id,String type,Long item,Map<String,Object> body) {
        var member = member(id,"EDITAR",true);
        var kind = kind(type);
        allow(body,kind.fields);
        var fields = pick(body,kind.fields);
        long saved;
        if (item == null) {
            fields.put("feligres_id",id);
            saved = db.insert(kind.table,fields);
        } else {
            entry(kind,id,item);
            db.update(kind.table,fields,"id=:id AND feligres_id=:person",map("id",item,"person",id));
            saved = item;
        }
        access.audit(Db.number(member,"iglesia_id"),item == null ? "CREAR":"EDITAR",kind.table.toUpperCase(Locale.ROOT),saved);
        return db.row(kind.table,saved,false);
    }

    @Transactional
    @Override
    public void curriculumArchive(long id,String type,long item,String reason,boolean restore) {
        var member = member(id,"EDITAR",true);
        var kind = kind(type);
        entry(kind,id,item);
        db.update(kind.table,LifecycleFields.archiveFields(reason,restore,access.actor()),"id=:id AND feligres_id=:person",
            map("id",item,"person",id));
        access.audit(Db.number(member,"iglesia_id"),restore ? "RESTAURAR":"ARCHIVAR",kind.table.toUpperCase(Locale.ROOT),item);
    }

    @Override
    public Map<String,Object> member(long id,String action,boolean lock) {
        var member = db.row("feligres",id,false);
        access.require("FELIGRESES",action,Db.number(member,"iglesia_id"));
        if (!lock) return member;
        member = db.row("feligres",id,true);
        access.require("FELIGRESES",action,Db.number(member,"iglesia_id"));
        return member;
    }

    private Map<String,Object> profile(Map<String,Object> input) {
        var fields = pick(input,PROFILE);
        if (fields.get("numero_documento") != null) fields.put("numero_documento",text(fields,"numero_documento").toUpperCase(Locale.ROOT));
        if (fields.get("tipo_documento") != null) catalog.active("tipo_identificacion","codigo",text(fields,"tipo_documento"));
        for (var country : List.of("pais_documento_codigo","pais_origen_codigo")) if (fields.get(country) != null) {
            catalog.active("pais","codigo_iso2",text(fields,country));
        }
        return fields;
    }

    private Curriculum kind(String type) {
        var result = CURRICULUM.get(type);
        if (result == null) throw ApiError.missing("Sección de currículum inexistente.");
        return result;
    }

    private void entry(Curriculum kind,long member,long item) {
        db.one("SELECT id FROM "+kind.table+" WHERE id=:id AND feligres_id=:person FOR UPDATE",map("id",item,"person",member));
    }

}
