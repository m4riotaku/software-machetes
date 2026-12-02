package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.util.TabularFiles;
import pe.edu.unsm.imssdarm.util.LifecycleFields;
import pe.edu.unsm.imssdarm.dto.Download;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.*;

@Service
@RequiredArgsConstructor
public class DocumentServiceImpl implements DocumentService {
    private record Origin(String field,long unit,Map<String,Object> details) {}
    private final Db db;
    private final Access access;
    private final FilesService files;
    private final TabularFiles formats;

    @Transactional
    @Override
    public Map<String,Object> issue(String type,long reference) {
        Origin origin=origin(type,reference);
        access.require("DOCUMENTOS","CREAR",origin.unit);
        var existing=db.optional("SELECT id,folio FROM documento_emitido WHERE tipo=:type AND registro_origen_id=:id AND vigente=1",
            map("type",type,"id",reference));
        if (existing.isPresent()) return info(existing.get());
        long version=1+db.count("SELECT COALESCE(MAX(numero_version),0) FROM documento_emitido WHERE tipo=:type AND registro_origen_id=:id",
            map("type",type,"id",reference));
        var folio=type+"-"+reference+"-"+version;
        List<String> lines=new ArrayList<>();
        lines.add("Folio: "+folio);
        origin.details.forEach((key,value)->lines.add(key+": "+Objects.toString(value,"—")));
        if (type.equals("CONSTANCIA_APORTE")) {
            lines.add("");
            lines.add("Constancia administrativa sin validez crediticia ni tributaria.");
        }
        long actor=access.actor();
        long file=files.save(origin.unit,actor,folio+".pdf","application/pdf",formats.pdf(type.replace('_',' '),lines));
        var fields=map("tipo",type,"folio",folio,"numero_version",version,"unidad_emisora_id",origin.unit,
            "archivo_id",file,"emitido_por",actor);
        fields.put(origin.field,reference);
        long id=db.insert("documento_emitido",fields);
        access.audit(origin.unit,"EMITIR","DOCUMENTO",id);
        return info(map("id",id,"folio",folio));
    }

    @Override
    public Download download(long id) {
        var row=db.row("documento_emitido",id,false);
        access.require("DOCUMENTOS","VER",Db.number(row,"unidad_emisora_id"));
        if (row.get("anulado_en")!=null) access.require("DOCUMENTOS","ANULAR",Db.number(row,"unidad_emisora_id"));
        return files.download(Db.number(row,"archivo_id"));
    }

    @Transactional
    @Override
    public void voidDocument(long id,String reason) {
        var row=db.row("documento_emitido",id,true);
        long unit=Db.number(row,"unidad_emisora_id");
        access.require("DOCUMENTOS","ANULAR",unit);
        if (row.get("anulado_en")!=null) throw ApiError.conflict("El documento ya está anulado.");
        db.update("documento_emitido",map("anulado_en",LifecycleFields.now(),"anulado_por",access.actor(),
            "motivo_anulacion",reason),"id=:id",map("id",id));
        access.audit(unit,"ANULAR","DOCUMENTO",id);
    }

    private Map<String,Object> info(Map<String,Object> output) {
        output.put("descarga","/api/documentos/"+output.get("id")+"/archivo");
        return output;
    }

    private Origin origin(String type,long id) {
        return switch(type) {
            case "CONSTANCIA_APORTE" -> {
                var a=db.row("aporte",id,true);
                long unit=Db.number(a,"iglesia_receptora_id");
                access.require("APORTES","VER",unit);
                if (a.get("anulado_en")!=null) throw ApiError.conflict("El aporte está anulado.");
                var f=db.row("feligres",Db.number(a,"feligres_id"),false);
                yield new Origin("aporte_id",unit,map("Iglesia",unitName(unit),"Aportante",fullName(f),
                    "Concepto",a.get("concepto"),"Monto",a.get("monto")+" "+a.get("moneda"),"Fecha",a.get("fecha_aporte")));
            }
            case "CERTIFICADO_BAUTISMO" -> {
                var member=db.row("feligres",id,true);
                long unit=Db.number(member,"iglesia_id");
                access.require("FELIGRESES","VER",unit);
                var b=db.one("SELECT * FROM bautismo WHERE feligres_id=:id FOR UPDATE",map("id",id));
                var m=db.row("ministro",Db.number(b,"ministro_id"),false);
                var place=b.get("iglesia_bautismo_id")!=null?unitName(Db.number(b,"iglesia_bautismo_id")):b.get("lugar_bautismo");
                yield new Origin("bautismo_feligres_id",unit,map("Feligrés",fullName(member),"Ministro",m.get("nombres")+" "+m.get("apellidos"),
                    "Lugar",place,"Fecha",b.get("fecha_bautismo")));
            }
            case "CARTA_TRASLADO" -> {
                var t=db.row("traslado",id,true);
                long unit=Db.number(t,"iglesia_origen_id");
                access.require("TRASLADOS","VER",unit);
                if (Set.of("CANCELADO","RECHAZADO").contains(t.get("estado"))) throw ApiError.conflict("El traslado está cerrado sin aceptación.");
                var names=db.rows("""
                    SELECT CONCAT_WS(' ',f.nombres,f.apellido_paterno,f.apellido_materno) AS nombre
                    FROM traslado_feligres d JOIN feligres f ON f.id=d.feligres_id WHERE d.traslado_id=:id ORDER BY d.posicion
                    """,map("id",id));
                var details=map("Iglesia origen",unitName(unit),"Iglesia destino",unitName(Db.number(t,"iglesia_destino_id")),
                    "Estado",t.get("estado"),"Solicitud",id);
                int index=0;
                for(var n:names) details.put("Feligrés "+(++index),n.get("nombre"));
                yield new Origin("traslado_id",unit,details);
            }
            case "ACTA_ELECCION" -> {
                var e=db.row("eleccion",id,true);
                long unit=Db.number(e,"unidad_id");
                access.require("ELECCIONES","VER",unit);
                if(e.get("archivado_en")!=null) throw ApiError.conflict("La elección está archivada.");
                var details=map("Unidad",unitName(unit),"Fecha de elección",e.get("fecha_eleccion"),
                    "Vigencia",e.get("fecha_desde")+" a "+e.get("fecha_hasta"));
                var roster=db.rows("""
                    SELECT c.nombre AS cargo, CONCAT_WS(' ',f.nombres,f.apellido_paterno,f.apellido_materno) AS oficial
                    FROM oficial_elegido o JOIN cargo c ON c.id=o.cargo_id JOIN feligres f ON f.id=o.feligres_id
                    WHERE o.eleccion_id=:id ORDER BY c.nombre,o.fecha_inicio
                    """,map("id",id));
                if(roster.isEmpty()) throw ApiError.conflict("La elección todavía no tiene oficiales.");
                int index=0;
                for(var role:roster) details.put((++index)+". "+role.get("cargo"),role.get("oficial"));
                yield new Origin("eleccion_id",unit,details);
            }
            default -> throw ApiError.bad("Tipo de documento desconocido.");
        };
    }

    private String unitName(long unit) { return (String)db.row("unidad_organizativa",unit,false).get("nombre"); }

    private String fullName(Map<String,Object> member) {
        return (member.get("nombres")+" "+member.get("apellido_paterno")+" "+Objects.toString(member.get("apellido_materno"),"")).strip();
    }
}
