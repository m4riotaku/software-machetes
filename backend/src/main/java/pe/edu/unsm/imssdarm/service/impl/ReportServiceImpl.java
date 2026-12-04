package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.util.TabularFiles;
import pe.edu.unsm.imssdarm.util.LifecycleFields;
import pe.edu.unsm.imssdarm.dto.Download;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
public class ReportServiceImpl implements ReportService {
    private static final String[] FILTERS={"unidad_id","desde","hasta","corte","condicion","situacion","nivel"};
    private final Db db;
    private final Access access;
    private final CatalogService catalogs;
    private final FilesService files;
    private final TabularFiles formats;
    private final ObjectMapper mapper;

    @Override
    public Map<String,Object> preview(String code,Map<String,Object> filters,int limit,long offset) {
        return report(code,filters,limit(limit),Math.max(offset,0),"VER");
    }

    @Transactional
    @Override
    public Map<String,Object> export(String code,Map<String,Object> body) {
        if (!(body.get("filtros") instanceof Map<?,?> raw)) throw ApiError.bad("Se requieren filtros.");
        Map<String,Object> filters=new LinkedHashMap<>();
        raw.forEach((key,value)->filters.put(key.toString(),value));
        long unit=id(filters,"unidad_id"), actor=access.actor();
        String format=choice(body,"formato","XLSX","PDF");
        var report=report(code,filters,5001,0,"EXPORTAR");
        @SuppressWarnings("unchecked")
        var rows=(List<Map<String,Object>>)report.get("filas");
        if (rows.size()>5000) throw ApiError.bad("Acote los filtros: la exportación admite hasta 5000 filas.");
        var now=LifecycleFields.now();
        long id=db.insert("exportacion_reporte",map("reporte_codigo",code,"unidad_id",unit,"solicitado_por",actor,
            "creado_en",now,"iniciado_en",now,"formato",format,"filtros",json(filters),"estado","PROCESANDO"));
        boolean excel=format.equals("XLSX");
        @SuppressWarnings("unchecked")
        var columns=(List<String>)report.get("columnas");
        List<String> lines=new ArrayList<>();
        if (!excel) for (var row:rows) {
            row.forEach((key,value)->lines.add(key.replace('_',' ') + ": " + Objects.toString(value,"—")));
            lines.add("");
        }
        byte[] bytes=excel ? formats.excel("Reporte",columns,rows):formats.pdf(code.replace('_',' '),lines);
        long file=files.save(unit,actor,"reporte-"+id+(excel?".xlsx":".pdf"),excel ?
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet":"application/pdf",bytes);
        var done=LifecycleFields.now();
        db.update("exportacion_reporte",map("estado","COMPLETADO","concluido_en",done,"archivo_id",file,
            "vence_en",done.plusDays(1)),"id=:id",map("id",id));
        access.audit(unit,"EXPORTAR","REPORTE",id);
        return map("id",id,"estado","COMPLETADO","descarga","/api/reportes/exportaciones/"+id+"/archivo","filas",rows.size());
    }

    @Override
    public Download download(long id) {
        var row=db.row("exportacion_reporte",id,false);
        access.require("REPORTES","EXPORTAR",Db.number(row,"unidad_id"));
        if (Db.number(row,"solicitado_por")!=access.actor()) throw ApiError.denied();
        if (!"COMPLETADO".equals(row.get("estado")) || ((LocalDateTime)row.get("vence_en")).isBefore(LifecycleFields.now())) {
            throw ApiError.missing("La exportación no está disponible.");
        }
        return files.download(Db.number(row,"archivo_id"));
    }

    // Última situación de cada feligrés a la fecha de corte, calculada una sola vez
    // (antes era una subconsulta por feligrés: lenta con un millón de registros).
    private static final String LAST_SITUATION = """
        SELECT t.feligres_id,t.situacion_nueva FROM (
            SELECT s.feligres_id,s.situacion_nueva,
                   ROW_NUMBER() OVER (PARTITION BY s.feligres_id ORDER BY s.fecha_movimiento DESC,s.id DESC) AS rn
            FROM movimiento_situacion_feligres s WHERE s.fecha_movimiento<=:cut
        ) t WHERE t.rn=1""";

    private Map<String,Object> report(String code,Map<String,Object> filters,int limit,long offset,String action) {
        allow(filters,FILTERS);
        long unit=id(filters,"unidad_id");
        access.require("REPORTES",action,unit);
        catalogs.active("definicion_reporte","codigo",code);
        LocalDate today=LocalDate.now(ZoneOffset.UTC);
        var from=filters.get("desde")==null?today.withDayOfYear(1):date(filters,"desde");
        var to=filters.get("hasta")==null?today:date(filters,"hasta");
        var cutoff=filters.get("corte")==null?today:date(filters,"corte");
        if (to.isBefore(from)) throw ApiError.bad("Rango de fechas invertido.");
        String situation=filters.get("situacion")==null?null:choice(filters,"situacion","ALTA","BAJA");
        String condition=filters.get("condicion")==null?null:choice(filters,"condicion","BAUTIZADO","ESCUELA_SABATICA");
        Long level=filters.get("nivel")==null?null:integer(filters,"nivel");
        var scope=access.scope("REPORTES",action,"x.unidad_id");
        var params=scope.bindings();
        params.putAll(map("unit",unit,"from",from,"to",to,"cut",cutoff,"instant",cutoff.plusDays(1).atStartOfDay().minusNanos(1000),
            "situation",situation,"condition",condition,"level",level,"limit",limit,"offset",offset));
        String cte=(scope.cte().isBlank()?"WITH RECURSIVE ":scope.cte().stripTrailing()+", ") + """
            rama(id) AS (
                SELECT id FROM unidad_organizativa WHERE id=:unit
                UNION ALL SELECT u.id FROM unidad_organizativa u JOIN rama r ON u.padre_id=r.id
            )
            """;
        String membership="""
            SELECT f.id,f.nombres,f.apellido_paterno,f.apellido_materno,a.iglesia_id AS unidad_id,
                   u.nombre AS iglesia,
                   CASE WHEN b.fecha_bautismo<=:cut THEN 'BAUTIZADO' ELSE 'ESCUELA_SABATICA' END AS condicion,
                   COALESCE(sm.situacion_nueva,'ALTA') AS situacion
            FROM feligres f JOIN feligres_afiliacion a ON a.feligres_id=f.id
            JOIN unidad_organizativa u ON u.id=a.iglesia_id LEFT JOIN bautismo b ON b.feligres_id=f.id
            LEFT JOIN (""" + LAST_SITUATION + ") sm ON sm.feligres_id=f.id\n" + """
            WHERE a.vigente_desde<=:instant AND (a.vigente_hasta IS NULL OR a.vigente_hasta>:instant)
            """;
        String scoped=" x WHERE x.unidad_id IN (SELECT id FROM rama) AND "+scope.clause();
        String sql=switch(code) {
            case "FELIGRESIA" -> "SELECT x.* FROM ("+membership+")"+scoped+
                " AND (:situation IS NULL OR x.situacion=:situation) AND (:condition IS NULL OR x.condicion=:condition) ORDER BY x.id";
            // Solo cuenta: no necesita la ficha ni el nombre de la iglesia (1 millón de filas a nivel nacional).
            case "CONDICION" -> """
                SELECT x.condicion,x.situacion,COUNT(*) AS total FROM (
                    SELECT a.iglesia_id AS unidad_id,
                           CASE WHEN b.fecha_bautismo<=:cut THEN 'BAUTIZADO' ELSE 'ESCUELA_SABATICA' END AS condicion,
                           COALESCE(sm.situacion_nueva,'ALTA') AS situacion
                    FROM feligres_afiliacion a JOIN rama ON rama.id=a.iglesia_id
                    LEFT JOIN bautismo b ON b.feligres_id=a.feligres_id
                    LEFT JOIN (""" + LAST_SITUATION + ") sm ON sm.feligres_id=a.feligres_id\n" + """
                    WHERE a.vigente_desde<=:instant AND (a.vigente_hasta IS NULL OR a.vigente_hasta>:instant)
                )"""+scoped+
                " AND (:situation IS NULL OR x.situacion=:situation) AND (:condition IS NULL OR x.condicion=:condition) GROUP BY x.condicion,x.situacion ORDER BY x.condicion,x.situacion";
            case "MISION_TRIMESTRAL","MISION_SEMESTRAL" -> mission(code,scoped);
            case "OFICIALES" -> """
                SELECT x.* FROM (
                    SELECT o.id,e.unidad_id,u.nombre AS unidad,e.nivel,c.nombre AS cargo,o.fecha_inicio,e.fecha_hasta,o.fecha_cese,
                        CONCAT_WS(' ',f.nombres,f.apellido_paterno,f.apellido_materno) AS oficial
                    FROM oficial_elegido o JOIN eleccion e ON e.id=o.eleccion_id JOIN unidad_organizativa u ON u.id=e.unidad_id
                    JOIN cargo c ON c.id=o.cargo_id JOIN feligres f ON f.id=o.feligres_id
                    WHERE e.archivado_en IS NULL AND o.fecha_inicio<=:cut AND e.fecha_hasta>=:cut
                    AND (o.fecha_cese IS NULL OR o.fecha_cese>:cut) AND (:level IS NULL OR e.nivel=:level)
                )
                """+scoped+" ORDER BY x.unidad,x.cargo,x.id";
            case "APORTES" -> """
                SELECT x.unidad_id,x.iglesia,x.concepto,x.moneda,COUNT(*) AS operaciones,SUM(x.monto) AS total
                FROM (SELECT a.iglesia_receptora_id AS unidad_id,u.nombre AS iglesia,a.concepto,a.moneda,a.monto FROM aporte a
                      JOIN unidad_organizativa u ON u.id=a.iglesia_receptora_id WHERE a.anulado_en IS NULL AND a.fecha_aporte BETWEEN :from AND :to)
                """+scoped+" GROUP BY x.unidad_id,x.iglesia,x.concepto,x.moneda ORDER BY x.unidad_id,x.concepto,x.moneda";
            default -> throw ApiError.missing("Reporte inexistente.");
        };
        var rows=db.rows(cte+sql+" LIMIT :limit OFFSET :offset",params);
        return map("reporte",code,"unidad_id",unit,"columnas",rows.isEmpty()?List.of():List.copyOf(rows.getFirst().keySet()),"filas",rows);
    }

    private String mission(String code,String scope) {
        boolean semester=code.equals("MISION_SEMESTRAL");
        String group=semester?"x.asociacion":"x.iglesia";
        String id=semester?"x.asociacion_id":"x.unidad_id";
        String period=semester?"IF(MONTH(x.periodo_inicio)<=6,1,2)":"QUARTER(x.periodo_inicio)";
        return "SELECT "+id+" AS agrupacion_id,"+group+" AS agrupacion,YEAR(x.periodo_inicio) AS anio,"+period+" AS periodo,"
            +"""
              SUM(x.personas_visitadas) AS personas_visitadas,SUM(x.enfermos_visitados) AS enfermos_visitados,
              SUM(x.nuevos_contactos) AS nuevos_contactos,SUM(x.estudios_biblicos) AS estudios_biblicos,
              SUM(x.bautizos_reportados) AS bautizos_reportados
              FROM (
                 SELECT a.*,a.iglesia_id AS unidad_id,u.nombre AS iglesia,p.id AS asociacion_id,p.nombre AS asociacion FROM actividad_misionera a
                 JOIN unidad_organizativa u ON u.id=a.iglesia_id JOIN unidad_organizativa p ON p.id=u.padre_id
                 WHERE a.archivado_en IS NULL AND a.periodo_inicio BETWEEN :from AND :to
              )
              """+scope+" GROUP BY "+id+","+group+",YEAR(x.periodo_inicio),"+period+" ORDER BY anio,periodo,agrupacion,agrupacion_id";
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException ex) { throw ApiError.bad("Filtros inválidos."); }
    }
}
