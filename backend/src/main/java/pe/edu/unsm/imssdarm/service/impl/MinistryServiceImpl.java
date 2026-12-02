package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;

import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.*;

@Service
@RequiredArgsConstructor
public class MinistryServiceImpl implements MinistryService {
    private static final String[] METRICS = {"personas_visitadas","enfermos_visitados","nuevos_contactos","estudios_biblicos",
        "bautizos_reportados","informe","plan_seguimiento"};
    private final Db db;
    private final Access access;
    private final OrganizationService organization;
    private final OperationsService operations;
    private final CatalogService catalog;

    @Transactional
    @Override
    public Map<String,Object> activity(Long id,Map<String,Object> body) {
        allow(body,concat(METRICS,"iglesia_id","periodo_tipo","periodo_inicio","indicadores","version_fila"));
        var fields=pick(body,METRICS);
        long church;
        long saved;
        if (id==null) {
            church=id(body,"iglesia_id");
            access.require("MISION","CREAR",church);
            db.row("iglesia",church,true);
            organization.requireActive(church);
            String kind=choice(body,"periodo_tipo","MENSUAL","TRIMESTRAL");
            var start=date(body,"periodo_inicio");
            if (start.getDayOfMonth()!=1 || (kind.equals("TRIMESTRAL") && (start.getMonthValue()-1)%3!=0)) {
                throw ApiError.bad("Use el primer día del mes o del trimestre.");
            }
            fields.putAll(map("iglesia_id",church,"periodo_tipo",kind,"periodo_inicio",start,"registrado_por",access.actor()));
            saved=db.insert("actividad_misionera",fields);
            operations.reserveMonths(saved,church,kind,start);
        } else {
            for (var key:List.of("iglesia_id","periodo_tipo","periodo_inicio")) if (body.containsKey(key)) {
                throw ApiError.bad("Archive y registre un nuevo reporte para corregir la iglesia o periodo.");
            }
            var current=operations.scopedRecord("actividades",id,"EDITAR",true);
            requireVersion(body,current);
            church=Db.number(current,"iglesia_id");
            if (current.get("archivado_en")!=null) throw ApiError.conflict("Restaure el reporte antes de editarlo.");
            fields.put("version_fila",Db.number(current,"version_fila")+1);
            db.update("actividad_misionera",fields,"id=:id",map("id",id));
            saved=id;
        }
        if (body.containsKey("indicadores")) {
            if (!(body.get("indicadores") instanceof Map<?,?> metrics) || metrics.size()>30) throw ApiError.bad("Indicadores inválidos.");
            for (var metric:metrics.entrySet()) {
                String code=metric.getKey().toString();
                catalog.active("indicador_misionero","codigo",code);
                var amount=decimal(map("valor",metric.getValue()),"valor");
                if (amount.signum()<0) throw ApiError.bad("El indicador debe ser positivo o cero.");
                db.execute("""
                    INSERT INTO actividad_misionera_indicador (actividad_id,indicador_codigo,valor) VALUES (:id,:code,:amount)
                    ON DUPLICATE KEY UPDATE valor=:amount
                    """,map("id",saved,"code",code,"amount",amount));
            }
        }
        access.audit(church,id==null?"CREAR":"EDITAR","ACTIVIDAD_MISIONERA",saved);
        return db.row("actividad_misionera",saved,false);
    }

    @Transactional
    @Override
    public Map<String,Object> election(Map<String,Object> body) {
        allow(body,"unidad_id","fecha_eleccion","fecha_desde","fecha_hasta","observaciones");
        long unit=id(body,"unidad_id");
        access.require("ELECCIONES","CREAR",unit);
        var location=db.row("unidad_organizativa",unit,true);
        organization.requireActive(unit);
        long level=Db.number(location,"nivel");
        var from=date(body,"fecha_desde");
        var to=date(body,"fecha_hasta");
        var chosen=date(body,"fecha_eleccion");
        if (level<3 || to.isBefore(from) || chosen.isAfter(to)) throw ApiError.bad("Nivel o periodo electoral inválido.");
        long saved=db.insert("eleccion",map("unidad_id",unit,"nivel",level,"fecha_eleccion",chosen,"fecha_desde",from,
            "fecha_hasta",to,"observaciones",optionalText(body,"observaciones"),"registrada_por",access.actor()));
        access.audit(unit,"CREAR","ELECCION",saved);
        return db.row("eleccion",saved,false);
    }

    @Transactional
    @Override
    public Map<String,Object> official(long election,Map<String,Object> body) {
        allow(body,"cargo_id","feligres_id","fecha_inicio");
        var snapshot=operations.scopedRecord("elecciones",election,"EDITAR",false);
        long unit=Db.number(snapshot,"unidad_id");
        db.row("unidad_organizativa",unit,true);
        var term=operations.scopedRecord("elecciones",election,"EDITAR",true);
        if (term.get("archivado_en")!=null) throw ApiError.conflict("La elección está archivada.");
        long person=id(body,"feligres_id"), role=id(body,"cargo_id"), level=Db.number(term,"nivel");
        catalog.active("cargo","id",role);
        var member=db.row("feligres",person,true);
        var start=date(body,"fecha_inicio");
        var end=(LocalDate)term.get("fecha_hasta");
        if (start.isBefore((LocalDate)term.get("fecha_desde")) || start.isAfter(end)) throw ApiError.bad("El nombramiento debe comenzar dentro del periodo de la elección.");
        if (!"ALTA".equals(member.get("situacion")) || db.count("""
            SELECT COUNT(*) FROM bautismo WHERE feligres_id=:id AND fecha_bautismo<=:day
            """,map("id",person,"day",term.get("fecha_eleccion")))!=1) {
            throw ApiError.conflict("El oficial debe estar en alta y bautizado en la fecha de elección.");
        }
        long church=Db.number(member,"iglesia_id");
        if (db.count("""
            WITH RECURSIVE ancestros AS (
                SELECT id,padre_id FROM unidad_organizativa WHERE id=:church
                UNION ALL SELECT u.id,u.padre_id FROM unidad_organizativa u JOIN ancestros a ON u.id=a.padre_id
            )
            SELECT COUNT(*) FROM ancestros WHERE id=:unit
            """,map("unit",unit,"church",church))!=1) throw ApiError.denied();
        if (db.count("""
            SELECT COUNT(*) FROM oficial_elegido o JOIN eleccion e ON e.id=o.eleccion_id
            WHERE e.unidad_id=:unit AND e.archivado_en IS NULL AND o.cargo_id=:role AND o.fecha_inicio<=:end
            AND e.fecha_hasta>=:start AND (o.fecha_cese IS NULL OR o.fecha_cese>:start)
            """,map("unit",unit,"role",role,"end",end,"start",start))>0) throw ApiError.conflict("El cargo ya tiene asignación en ese periodo.");
        long id=db.insert("oficial_elegido",map("eleccion_id",election,"nivel",level,"cargo_id",role,
            "feligres_id",person,"fecha_inicio",start));
        access.audit(unit,"ELEGIR","OFICIAL",id);
        return db.row("oficial_elegido",id,false);
    }

    @Transactional
    @Override
    public Map<String,Object> endOfficial(long election,long official,Map<String,Object> body) {
        allow(body,"fecha_cese","motivo");
        var snapshot=operations.scopedRecord("elecciones",election,"EDITAR",false);
        long unit=Db.number(snapshot,"unidad_id");
        db.row("unidad_organizativa",unit,true);
        var term=operations.scopedRecord("elecciones",election,"EDITAR",true);
        if (term.get("archivado_en")!=null) throw ApiError.conflict("La elección está archivada.");
        var current=db.one("SELECT * FROM oficial_elegido WHERE id=:id AND eleccion_id=:election FOR UPDATE",map("id",official,"election",election));
        var date=date(body,"fecha_cese");
        if (date.isAfter(((LocalDate)term.get("fecha_hasta")).plusDays(1)) || date.isBefore((LocalDate)current.get("fecha_inicio"))) {
            throw ApiError.bad("Fecha de cese incompatible con el cargo.");
        }
        if (current.get("fecha_cese")!=null) throw ApiError.conflict("El oficial ya tiene un cese.");
        db.update("oficial_elegido",map("fecha_cese",date,"motivo_cese",text(body,"motivo"),"cese_por",access.actor()),"id=:id",map("id",official));
        access.audit(unit,"CESAR","OFICIAL",official);
        return db.row("oficial_elegido",official,false);
    }
}
