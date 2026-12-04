package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.util.LifecycleFields;

import java.nio.ByteBuffer;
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
public class OperationsServiceImpl implements OperationsService {
    private record Resource(String table,String module,String unit) {}
    private static final Map<String,Resource> RESOURCES = Map.of(
        "bienes", new Resource("bien_patrimonial","PATRIMONIO","iglesia_id"),
        "instituciones",new Resource("institucion","ORGANIZACION","unidad_id"),
        "aportes",new Resource("aporte","APORTES","iglesia_receptora_id"),
        "actividades",new Resource("actividad_misionera","MISION","iglesia_id"),
        "elecciones",new Resource("eleccion","ELECCIONES","unidad_id"));
    private static final String[] ASSET = {"nombre","tipo_bien","tipo_tenencia","material_construccion","conservacion","direccion",
        "descripcion","codigo_inventario","fecha_alta"};
    private static final String[] INSTITUTION = {"nombre","tipo","direccion","descripcion"};
    private final Db db;
    private final Access access;
    private final OrganizationService organization;
    private final CatalogService catalogs;

    @Override
    public List<Map<String,Object>> list(String name,Long unit,int limit,long after) {
        var r = resource(name);
        access.some(r.module,"VER");
        var scope = access.scope(r.module,"VER","r."+r.unit);
        var params = scope.bindings();
        params.putAll(map("unit",unit,"after",after,"limit",limit(limit)));
        return db.rows(scope.cte()+"SELECT r.* FROM "+r.table+" r WHERE r.id>:after AND (:unit IS NULL OR r."+r.unit+"=:unit) AND "+
            scope.clause()+" ORDER BY r.id LIMIT :limit",params);
    }

    @Override
    public List<Map<String,Object>> contributions(Long church,LocalDate from,LocalDate to,int limit,long after) {
        var r = resource("aportes");
        access.some(r.module,"VER");
        var scope = access.scope(r.module,"VER","r."+r.unit);
        var params = scope.bindings();
        params.putAll(map("unit",church,"from",from,"to",to,"after",after,"limit",limit(limit)));
        return db.rows(scope.cte()+"""
            SELECT r.*,f.nombres,f.apellido_paterno,f.apellido_materno,f.numero_documento
            FROM aporte r JOIN feligres f ON f.id=r.feligres_id
            WHERE r.id>:after AND (:unit IS NULL OR r.iglesia_receptora_id=:unit)
            AND (:from IS NULL OR r.fecha_aporte>=:from) AND (:to IS NULL OR r.fecha_aporte<=:to) AND
            """+" "+
            scope.clause()+" ORDER BY r.id LIMIT :limit",params);
    }

    @Override
    public Map<String,Object> read(String name,long id) {
        var r = resource(name);
        var result = scoped(r,id,"VER",false);
        if (name.equals("bienes")) result.put("movimientos",db.rows("""
            SELECT * FROM movimiento_patrimonial WHERE bien_id=:id ORDER BY fecha_movimiento,id
            """,map("id",id)));
        if (name.equals("actividades")) result.put("indicadores",db.rows("""
            SELECT indicador_codigo,valor FROM actividad_misionera_indicador WHERE actividad_id=:id ORDER BY indicador_codigo
            """,map("id",id)));
        if (name.equals("elecciones")) result.put("oficiales",db.rows("""
            SELECT o.*,c.nombre AS cargo,f.nombres,f.apellido_paterno,f.apellido_materno
            FROM oficial_elegido o JOIN cargo c ON c.id=o.cargo_id JOIN feligres f ON f.id=o.feligres_id
            WHERE eleccion_id=:id ORDER BY o.id
            """,map("id",id)));
        return result;
    }

    @Transactional
    @Override
    public Map<String,Object> simple(String resource,Long id,Map<String,Object> body) {
        var r=resource(resource);
        boolean property=resource.equals("bienes");
        if (!property && !resource.equals("instituciones")) throw ApiError.missing("Operación inexistente.");
        String[] allowed=property ? ASSET:INSTITUTION;
        allow(body,concat(allowed,id==null ? r.unit:"version_fila"));
        var fields=pick(body,allowed);
        long unit;
        long saved;
        if (id==null) {
            unit=id(body,r.unit);
            access.require(r.module,"CREAR",unit);
            db.row(property ? "iglesia":"unidad_organizativa",unit,true);
            organization.requireActive(unit);
            fields.put(r.unit,unit);
            if (property) fields.put("registrado_por",access.actor());
        } else {
            var current=scoped(r,id,"EDITAR",true);
            unit=Db.number(current,r.unit);
            if (property) {
                requireVersion(body,current);
                if (current.get("fecha_resolucion")!=null) throw ApiError.conflict("El bien está cerrado.");
                if (fields.containsKey("fecha_alta")) throw ApiError.bad("La fecha de alta se establece al registrar el bien.");
                fields.put("version_fila",Db.number(current,"version_fila")+1);
            } else if (current.get("archivado_en")!=null) throw ApiError.conflict("La institución está archivada.");
        }
        String typeColumn=property ? "tipo_bien":"tipo";
        if (fields.containsKey(typeColumn)) catalogs.active(property ? "tipo_bien_patrimonial":"tipo_institucion","codigo",text(fields,typeColumn));
        if (id==null) saved=db.insert(r.table,fields);
        else {
            db.update(r.table,fields,"id=:id",map("id",id));
            saved=id;
        }
        access.audit(unit,id==null ? "CREAR":"EDITAR",r.table.toUpperCase(Locale.ROOT),saved);
        return db.row(r.table,saved,false);
    }

    @Transactional
    @Override
    public Map<String,Object> assetMove(long id,Map<String,Object> body) {
        allow(body,"tipo","iglesia_destino_id","fecha_movimiento","motivo","version_fila");
        var r=resource("bienes");
        var existing=scoped(r,id,"RESOLVER",false);
        long origin=Db.number(existing,r.unit);
        String type=choice(body,"tipo","TRANSFERENCIA","LIQUIDACION","DEVOLUCION","BAJA");
        Long destination=body.get("iglesia_destino_id")==null ? null:id(body,"iglesia_destino_id");
        if (type.equals("TRANSFERENCIA")!=(destination!=null) || (destination!=null && destination==origin)) throw ApiError.bad("Destino inválido.");
        if (destination!=null) access.require(r.module,"RESOLVER",destination);
        db.rows("SELECT id FROM iglesia WHERE id IN (:ids) ORDER BY id FOR UPDATE",map("ids",destination==null?List.of(origin):List.of(origin,destination)));
        var row=scoped(r,id,"RESOLVER",true);
        requireVersion(body,row);
        if (row.get("fecha_resolucion")!=null || Db.number(row,r.unit)!=origin) throw ApiError.conflict("El bien cambió de estado.");
        var date=date(body,"fecha_movimiento");
        if (date.isBefore((LocalDate)row.get("fecha_alta")) || date.isAfter(LocalDate.now(ZoneOffset.UTC)) ||
                db.count("SELECT COUNT(*) FROM movimiento_patrimonial WHERE bien_id=:id AND fecha_movimiento>:day",map("id",id,"day",date))>0) {
            throw ApiError.bad("Fecha incompatible con el historial patrimonial.");
        }
        if (destination!=null) organization.requireActive(destination);
        db.insert("movimiento_patrimonial",map("bien_id",id,"tipo",type,"iglesia_origen_id",origin,"iglesia_destino_id",destination,
            "fecha_movimiento",date,"motivo",text(body,"motivo"),"registrado_por",access.actor()));
        db.update(r.table,map("iglesia_id",destination==null ? origin:destination,"fecha_resolucion",destination==null ? date:null,
            "version_fila",Db.number(row,"version_fila")+1),"id=:id",map("id",id));
        access.audit(origin,type,"BIEN_PATRIMONIAL",id);
        return db.row(r.table,id,false);
    }

    @Transactional
    @Override
    public Map<String,Object> contribution(Map<String,Object> body,String idempotency) {
        allow(body,"feligres_id","iglesia_receptora_id","concepto","metodo_codigo","monto","moneda","fecha_aporte");
        long church=id(body,"iglesia_receptora_id"), person=id(body,"feligres_id");
        access.require("APORTES","CREAR",church);
        db.row("iglesia",church,true);
        organization.requireActive(church);
        var member=db.row("feligres",person,true);
        if (Db.number(member,"iglesia_id")!=church) access.require("FELIGRESES","VER",Db.number(member,"iglesia_id"));
        String currency=body.get("moneda")==null ? inheritedCurrency(church):text(body,"moneda").toUpperCase(Locale.ROOT);
        String concept=code(body,"concepto");
        catalogs.active("concepto_aporte","codigo",concept);
        if (body.get("metodo_codigo")!=null) catalogs.active("metodo_aporte","codigo",text(body,"metodo_codigo"));
        catalogs.active("moneda","codigo_iso3",currency);
        long scale=db.count("SELECT decimales FROM moneda WHERE codigo_iso3=:currency",map("currency",currency));
        var amount=decimal(body,"monto");
        if (amount.signum()<=0 || amount.stripTrailingZeros().scale()>scale) throw ApiError.bad("Importe o decimales incompatibles con la moneda.");
        var date=date(body,"fecha_aporte");
        if (date.isAfter(LocalDate.now(ZoneOffset.UTC))) throw ApiError.bad("La fecha de aporte no puede ser futura.");
        byte[] key=uuid(idempotency);
        if (key!=null) {
            var previous=db.optional("SELECT * FROM aporte WHERE iglesia_receptora_id=:id AND clave_operacion=:key FOR UPDATE",
                map("id",church,"key",key));
            if (previous.isPresent()) {
                var row=previous.get();
                if (Db.number(row,"feligres_id")!=person || decimal(row,"monto").compareTo(amount)!=0 ||
                        !currency.equals(row.get("moneda")) || !concept.equals(row.get("concepto")) ||
                        !date.equals(row.get("fecha_aporte")) || !Objects.equals(body.get("metodo_codigo"),row.get("metodo_codigo"))) {
                    throw ApiError.conflict("La clave de operación pertenece a un aporte diferente.");
                }
                return row;
            }
        }
        long saved=db.insert("aporte",map("feligres_id",person,"iglesia_receptora_id",church,"concepto",concept,
            "monto",amount,"moneda",currency,"fecha_aporte",date,"metodo_codigo",body.get("metodo_codigo"),
            "registrado_por",access.actor(),"clave_operacion",key));
        access.audit(church,"CREAR","APORTE",saved);
        return db.row("aporte",saved,false);
    }

    @Transactional
    @Override
    public Map<String,Object> annul(long id,Map<String,Object> body) {
        allow(body,"motivo","version_fila");
        var r=resource("aportes");
        var row=scoped(r,id,"ANULAR",true);
        requireVersion(body,row);
        if (row.get("anulado_en")!=null) throw ApiError.conflict("El aporte ya fue anulado.");
        String reason=text(body,"motivo");
        long actor=access.actor();
        var fields=map("anulado_en",LifecycleFields.now(),"anulado_por",actor,"motivo_anulacion",reason);
        db.update("documento_emitido",fields,"aporte_id=:id AND anulado_en IS NULL",map("id",id));
        fields.put("version_fila",Db.number(row,"version_fila")+1);
        db.update("aporte",fields,"id=:id",map("id",id));
        access.audit(Db.number(row,r.unit),"ANULAR","APORTE",id);
        return db.row("aporte",id,false);
    }

    @Transactional
    @Override
    public Map<String,Object> archive(String name,long id,Map<String,Object> body,boolean restore) {
        if (!Set.of("instituciones","actividades","elecciones").contains(name)) throw ApiError.bad("El recurso usa un flujo de cierre específico.");
        var r=resource(name);
        var row=scoped(r,id,restore?"RESTAURAR":"ARCHIVAR",false);
        if (name.equals("actividades")) db.row("iglesia",Db.number(row,r.unit),true);
        if (name.equals("elecciones")) db.row("unidad_organizativa",Db.number(row,r.unit),true);
        row=scoped(r,id,restore?"RESTAURAR":"ARCHIVAR",true);
        if (restore==(row.get("archivado_en")==null)) throw ApiError.conflict("El registro ya está en ese estado.");
        long unit=Db.number(row,r.unit);
        if (restore) organization.requireActive(unit);
        String reason=restore ? null:text(body,"motivo");
        long actor=access.actor();
        var fields=LifecycleFields.archiveFields(reason,restore,actor);
        if (row.get("version_fila")!=null) {
            requireVersion(body,row);
            fields.put("version_fila",Db.number(row,"version_fila")+1);
        }
        if (name.equals("elecciones") && restore && db.count("""
            SELECT COUNT(*) FROM oficial_elegido anterior JOIN eleccion ae ON ae.id=anterior.eleccion_id
            JOIN oficial_elegido vigente ON vigente.cargo_id=anterior.cargo_id
            JOIN eleccion ve ON ve.id=vigente.eleccion_id AND ve.unidad_id=ae.unidad_id
            WHERE ae.id=:id AND ve.id<>ae.id AND ve.archivado_en IS NULL
            AND anterior.fecha_inicio<=ve.fecha_hasta AND vigente.fecha_inicio<=ae.fecha_hasta
            AND (anterior.fecha_cese IS NULL OR anterior.fecha_cese>vigente.fecha_inicio)
            AND (vigente.fecha_cese IS NULL OR vigente.fecha_cese>anterior.fecha_inicio)
            """,map("id",id))>0) throw ApiError.conflict("Restaurar la elección superpondría asignaciones vigentes.");
        if (name.equals("actividades") && !restore) db.execute("DELETE FROM reserva_mes_actividad WHERE actividad_id=:id",map("id",id));
        db.update(r.table,fields,"id=:id",map("id",id));
        if (name.equals("actividades") && restore) reserveMonths(id,unit,(String)row.get("periodo_tipo"),(LocalDate)row.get("periodo_inicio"));
        if (name.equals("elecciones") && !restore) db.update("documento_emitido",map("anulado_en",LifecycleFields.now(),
            "anulado_por",actor,"motivo_anulacion",reason),"eleccion_id=:id AND anulado_en IS NULL",map("id",id));
        access.audit(unit,restore?"RESTAURAR":"ARCHIVAR",r.table.toUpperCase(Locale.ROOT),id);
        return db.row(r.table,id,false);
    }

    @Override
    public Map<String,Object> scopedRecord(String name,long id,String operation,boolean lock) {
        return scoped(resource(name),id,operation,lock);
    }

    private Map<String,Object> scoped(Resource r,long id,String action,boolean lock) {
        var row=db.row(r.table,id,false);
        access.require(r.module,action,Db.number(row,r.unit));
        if (!lock) return row;
        row=db.row(r.table,id,true);
        access.require(r.module,action,Db.number(row,r.unit));
        return row;
    }

    @Override
    public void reserveMonths(long id,long church,String kind,LocalDate start) {
        int months=kind.equals("MENSUAL")?1:3;
        for (int offset=0;offset<months;offset++) db.put("reserva_mes_actividad",map("iglesia_id",church,"mes",start.plusMonths(offset),
            "actividad_id",id,"periodo_tipo",kind,"periodo_inicio",start));
    }

    private String inheritedCurrency(long unit) {
        return db.optional("""
            WITH RECURSIVE rama AS (
                SELECT id,padre_id,0 AS distancia FROM unidad_organizativa WHERE id=:id
                UNION ALL SELECT u.id,u.padre_id,r.distancia+1 FROM unidad_organizativa u JOIN rama r ON r.padre_id=u.id
            )
            SELECT c.moneda_codigo FROM rama r JOIN configuracion_unidad c ON c.unidad_id=r.id
            WHERE c.moneda_codigo IS NOT NULL ORDER BY r.distancia LIMIT 1
            """,map("id",unit)).map(row->(String)row.get("moneda_codigo")).orElse("PEN");
    }

    private Resource resource(String key) {
        var r=RESOURCES.get(key);
        if (r==null) throw ApiError.missing("Recurso desconocido.");
        return r;
    }

    private byte[] uuid(String raw) {
        if (raw==null || raw.isBlank()) return null;
        try {
            UUID uuid=UUID.fromString(raw);
            return ByteBuffer.allocate(16).putLong(uuid.getMostSignificantBits()).putLong(uuid.getLeastSignificantBits()).array();
        } catch (IllegalArgumentException ex) { throw ApiError.bad("Idempotency-Key debe ser UUID."); }
    }
}
