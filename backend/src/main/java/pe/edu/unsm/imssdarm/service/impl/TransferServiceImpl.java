package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.util.LifecycleFields;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.*;

@Service
@RequiredArgsConstructor
public class TransferServiceImpl implements TransferService {
    private final Db db;
    private final Access access;
    private final OrganizationService organization;

    @Override
    public List<Map<String,Object>> list(String state,int limit,long after) {
        access.some("TRASLADOS","VER");
        var scope = access.scope("TRASLADOS","VER","t.iglesia_origen_id");
        var params = scope.bindings();
        params.putAll(map("state",state,"limit",limit(limit),"after",after));
        String destination = scope.clause().replace("t.iglesia_origen_id","t.iglesia_destino_id");
        return db.rows(scope.cte()+"""
            SELECT t.*,o.nombre AS iglesia_origen,d.nombre AS iglesia_destino
            FROM traslado t JOIN unidad_organizativa o ON o.id=t.iglesia_origen_id
            JOIN unidad_organizativa d ON d.id=t.iglesia_destino_id
            WHERE t.id>:after AND (:state IS NULL OR t.estado=:state) AND (
            """+scope.clause()+" OR "+destination+") ORDER BY t.id LIMIT :limit",params);
    }

    @Override
    public Map<String,Object> read(long id) {
        var scope = access.scope("TRASLADOS","VER","t.iglesia_origen_id");
        var params = scope.bindings();
        params.put("id",id);
        var row = db.one(scope.cte()+"SELECT * FROM traslado t WHERE t.id=:id AND ("+scope.clause()+" OR "+
            scope.clause().replace("t.iglesia_origen_id","t.iglesia_destino_id")+")",params);
        row.put("participantes",db.rows("""
            SELECT d.feligres_id,d.posicion,f.nombres,f.apellido_paterno,f.apellido_materno
            FROM traslado_feligres d JOIN feligres f ON f.id=d.feligres_id WHERE d.traslado_id=:id ORDER BY d.posicion
            """,map("id",id)));
        return row;
    }

    @Transactional
    @Override
    public Map<String,Object> create(Map<String,Object> body) {
        allow(body,"iglesia_origen_id","iglesia_destino_id","feligreses","motivo");
        long origin = id(body,"iglesia_origen_id"), destination = id(body,"iglesia_destino_id");
        if (origin == destination) throw ApiError.bad("Indique dos iglesias distintas.");
        access.require("TRASLADOS","CREAR",origin);
        List<Long> members = ids(body,"feligreses",250);
        lockChurches(origin,destination);
        organization.requireActive(origin);
        organization.requireActive(destination);
        var people = lockMembers(members);
        if (people.size()!=members.size() || people.stream().anyMatch(f -> Db.number(f,"iglesia_id")!=origin || !"ALTA".equals(f.get("situacion")))) {
            throw ApiError.conflict("Los participantes deben pertenecer a la iglesia de origen y estar en alta.");
        }
        String type = members.size()==1 ? "INDIVIDUAL":"MASIVO";
        long id = db.insert("traslado",map("tipo",type,"iglesia_origen_id",origin,"iglesia_destino_id",destination,
            "motivo",optionalText(body,"motivo"),"solicitado_por",access.actor()));
        for (int index=0;index<members.size();index++) {
            long member = members.get(index);
            db.put("traslado_feligres",map("traslado_id",id,"feligres_id",member,"tipo",type,"posicion",index+1));
            db.put("reserva_traslado_feligres",map("traslado_id",id,"feligres_id",member,"iglesia_origen_id",origin));
        }
        access.audit(origin,"CREAR","TRASLADO",id);
        return map("id",id,"tipo",type,"estado","PENDIENTE","version_fila",0);
    }

    @Transactional
    @Override
    public Map<String,Object> resolve(long id,Map<String,Object> body) {
        allow(body,"estado","motivo","version_fila");
        String result = choice(body,"estado","ACEPTADO","RECHAZADO","CANCELADO");
        var snapshot = db.row("traslado",id,false);
        long origin = Db.number(snapshot,"iglesia_origen_id"), destination = Db.number(snapshot,"iglesia_destino_id");
        long scope = result.equals("CANCELADO") ? origin:destination;
        access.require("TRASLADOS","RESOLVER",scope);
        lockChurches(origin,destination);
        List<Long> members = db.rows("SELECT feligres_id FROM traslado_feligres WHERE traslado_id=:id ORDER BY feligres_id",
            map("id",id)).stream().map(row->Db.number(row,"feligres_id")).toList();
        if (members.isEmpty()) throw ApiError.conflict("El traslado no tiene participantes.");
        lockMembers(members);
        var transfer = db.row("traslado",id,true);
        requireVersion(body,transfer);
        if (!"PENDIENTE".equals(transfer.get("estado"))) throw ApiError.conflict("El traslado ya fue resuelto.");
        long actor = access.actor();
        var instant = LifecycleFields.now();
        if (result.equals("ACEPTADO")) organization.requireActive(destination);
        if (db.execute("DELETE FROM reserva_traslado_feligres WHERE traslado_id=:id",map("id",id))!=members.size()) {
            throw ApiError.conflict("Las reservas del traslado son inconsistentes.");
        }
        long version = Db.number(transfer,"version_fila")+1;
        db.update("traslado",map("estado",result,"resuelto_por",actor,"resuelto_en",instant,"version_fila",version,
            "motivo_resolucion",result.equals("ACEPTADO") ? optionalText(body,"motivo"):text(body,"motivo")),"id=:id",map("id",id));
        if (result.equals("ACEPTADO")) for (long member : members) {
            int closed = db.execute("""
                UPDATE feligres_afiliacion SET vigente_hasta=:now WHERE feligres_id=:id AND iglesia_id=:origin AND abierto=1
                """,map("now",instant,"id",member,"origin",origin));
            if (closed!=1) throw ApiError.conflict("Falta una afiliación vigente en la iglesia de origen.");
            db.execute("UPDATE feligres SET iglesia_id=:church,version_fila=version_fila+1 WHERE id=:id",
                map("church",destination,"id",member));
            db.insert("feligres_afiliacion",map("feligres_id",member,"iglesia_id",destination,"vigente_desde",instant,
                "traslado_id",id,"motivo","Traslado aceptado","registrado_por",actor));
        }
        access.audit(scope,result,"TRASLADO",id);
        return map("id",id,"estado",result,"version_fila",version);
    }

    private List<Map<String,Object>> lockMembers(List<Long> members) {
        return db.rows("SELECT * FROM feligres WHERE id IN (:ids) ORDER BY id FOR UPDATE",map("ids",members));
    }

    private void lockChurches(long origin,long destination) {
        if (db.rows("SELECT id FROM iglesia WHERE id IN (:ids) ORDER BY id FOR UPDATE",map("ids",List.of(origin,destination))).size()!=2) {
            throw ApiError.missing("Iglesia de origen o destino inexistente.");
        }
    }
}
