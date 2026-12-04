package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.util.DocumentPdf;
import pe.edu.unsm.imssdarm.util.DocumentPdf.Spec;
import static pe.edu.unsm.imssdarm.util.DocumentPdf.Run.*;
import static pe.edu.unsm.imssdarm.util.DocumentPdf.longDate;
import pe.edu.unsm.imssdarm.util.LifecycleFields;
import pe.edu.unsm.imssdarm.dto.Download;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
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
    private record Origin(String field,long unit,Spec spec) {}
    private static final ZoneId LIMA=ZoneId.of("America/Lima");
    private final Db db;
    private final Access access;
    private final FilesService files;
    private final DocumentPdf pdf;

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
        long actor=access.actor();
        byte[] content=pdf.render(origin.spec,folio,LocalDate.now(LIMA));
        long file=files.save(origin.unit,actor,folio+".pdf","application/pdf",content);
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
                String concept=catalogName("concepto_aporte",a.get("concepto"));
                String amount=money(a.get("monto"),a.get("moneda"));
                var spec=Spec.letter().kicker("Constancia").title("Constancia de aporte")
                    .body(plain("La "+unitName(unit)+" deja constancia de que"),bold(fullName(f)),
                        plain("("+f.get("tipo_documento")+" "+f.get("numero_documento")+") entregó el"),bold(longDate(a.get("fecha_aporte"))),
                        plain("un aporte por concepto de "+concept.toLowerCase(Locale.ROOT)+" de"),bold(amount+","),
                        plain("registrado en la tesorería de la iglesia con el número "+id+"."))
                    .detail("Aportante",fullName(f)).detail("Documento",f.get("tipo_documento")+" "+f.get("numero_documento"))
                    .detail("Concepto",concept).detail("Monto",amount).detail("Fecha",longDate(a.get("fecha_aporte")))
                    .detail("Medio de pago",catalogName("metodo_aporte",a.get("metodo_codigo"))).detail("Iglesia receptora",unitName(unit))
                    .note("Constancia administrativa sin validez crediticia ni tributaria.")
                    .sign("Tesorería","Iglesia receptora");
                issuer(spec,unit);
                yield new Origin("aporte_id",unit,spec);
            }
            case "CERTIFICADO_BAUTISMO" -> {
                var member=db.row("feligres",id,true);
                long unit=Db.number(member,"iglesia_id");
                access.require("FELIGRESES","VER",unit);
                var b=db.one("SELECT * FROM bautismo WHERE feligres_id=:id FOR UPDATE",map("id",id));
                var m=db.row("ministro",Db.number(b,"ministro_id"),false);
                String minister=(m.get("nombres")+" "+m.get("apellidos")).strip();
                String role=switch(Objects.toString(m.get("funcion"),"")) {
                    case "ANCIANO" -> "el anciano"; case "PASTOR_INVITADO" -> "el pastor invitado"; case "PASTOR" -> "el pastor"; default -> "el ministro";
                };
                String place=b.get("iglesia_bautismo_id")!=null?"la "+unitName(Db.number(b,"iglesia_bautismo_id")):Objects.toString(b.get("lugar_bautismo"),"—");
                var spec=Spec.certificate().title("Certificado de Bautismo")
                    .lead("Por medio del presente se certifica que")
                    .name(fullName(member))
                    .body(plain("con "+member.get("tipo_documento")+" "+member.get("numero_documento")+", recibió el santo bautismo por inmersión, en el nombre del Padre, del Hijo y del Espíritu Santo, el"),
                        bold(longDate(b.get("fecha_bautismo"))+","),plain("en"),bold(place+","),plain("oficiado por "+role),bold(minister+","),
                        plain("y desde entonces forma parte, como miembro, de la Iglesia Adventista del Séptimo Día."))
                    .verse("«Id, y haced discípulos a todas las naciones, bautizándolos en el nombre del Padre, y del Hijo, y del Espíritu Santo.»  Mateo 28:19")
                    .sign(minister,"Ministro oficiante").sign("Secretaría de iglesia",unitName(unit));
                issuer(spec,unit);
                yield new Origin("bautismo_feligres_id",unit,spec);
            }
            case "CARTA_TRASLADO" -> {
                var t=db.row("traslado",id,true);
                long unit=Db.number(t,"iglesia_origen_id");
                access.require("TRASLADOS","VER",unit);
                if (Set.of("CANCELADO","RECHAZADO").contains(t.get("estado"))) throw ApiError.conflict("El traslado está cerrado sin aceptación.");
                var names=db.rows("""
                    SELECT CONCAT_WS(' ',f.nombres,f.apellido_paterno,f.apellido_materno) AS nombre,
                           CONCAT_WS(' ',f.tipo_documento,f.numero_documento) AS documento
                    FROM traslado_feligres d JOIN feligres f ON f.id=d.feligres_id WHERE d.traslado_id=:id ORDER BY d.posicion
                    """,map("id",id));
                String destination=unitName(Db.number(t,"iglesia_destino_id"));
                boolean accepted="ACEPTADO".equals(t.get("estado"));
                List<String[]> rows=new ArrayList<>();
                int index=0;
                for (var n:names) rows.add(new String[]{String.valueOf(++index),Objects.toString(n.get("nombre"),""),Objects.toString(n.get("documento"),"")});
                var spec=Spec.letter().kicker("Carta de traslado").title("Traslado de membresía")
                    .body(plain("Estimados hermanos de la"),bold(destination+":"),
                        plain(names.size()==1
                            ?"por la presente, la "+unitName(unit)+" comunica que el miembro indicado a continuación solicita el traslado de su membresía a su iglesia. Lo encomendamos a su cuidado pastoral y comunión fraterna."
                            :"por la presente, la "+unitName(unit)+" comunica que los "+names.size()+" miembros indicados a continuación solicitan el traslado de su membresía a su iglesia. Los encomendamos a su cuidado pastoral y comunión fraterna."))
                    .detail("Iglesia de origen",unitName(unit)).detail("Iglesia de destino",destination)
                    .detail("Solicitud","N.° "+id+" · "+longDate(t.get("solicitado_en")))
                    .detail("Estado",accepted?"Aceptado el "+longDate(t.get("resuelto_en")):"Pendiente de aceptación por la iglesia de destino")
                    .table(new String[]{"N.°","Miembro","Documento"},rows)
                    .sign("Secretaría de iglesia",unitName(unit)).sign("Pastor de distrito","Visto bueno");
                if (t.get("motivo")!=null) spec.detail("Motivo",t.get("motivo"));
                issuer(spec,unit);
                yield new Origin("traslado_id",unit,spec);
            }
            case "ACTA_ELECCION" -> {
                var e=db.row("eleccion",id,true);
                long unit=Db.number(e,"unidad_id");
                access.require("ELECCIONES","VER",unit);
                if(e.get("archivado_en")!=null) throw ApiError.conflict("La elección está archivada.");
                var roster=db.rows("""
                    SELECT c.nombre AS cargo, CONCAT_WS(' ',f.nombres,f.apellido_paterno,f.apellido_materno) AS oficial
                    FROM oficial_elegido o JOIN cargo c ON c.id=o.cargo_id JOIN feligres f ON f.id=o.feligres_id
                    WHERE o.eleccion_id=:id ORDER BY c.nombre,o.fecha_inicio
                    """,map("id",id));
                if(roster.isEmpty()) throw ApiError.conflict("La elección todavía no tiene oficiales.");
                List<String[]> rows=new ArrayList<>();
                for(var r:roster) rows.add(new String[]{Objects.toString(r.get("cargo"),""),Objects.toString(r.get("oficial"),"")});
                var spec=Spec.letter().kicker("Acta").title("Acta de elección de oficiales")
                    .body(plain("En la"),bold(unitName(unit)+","),plain("el"),bold(longDate(e.get("fecha_eleccion"))+","),
                        plain("reunida la junta conforme al reglamento de la iglesia, se eligió a los oficiales que servirán desde el"),
                        bold(longDate(e.get("fecha_desde"))),plain("hasta el"),bold(longDate(e.get("fecha_hasta"))+","),
                        plain("según el detalle siguiente:"))
                    .table(new String[]{"Cargo","Oficial elegido"},rows)
                    .sign("Presidencia","Comisión de nombramientos").sign("Secretaría","Comisión de nombramientos");
                if (e.get("observaciones")!=null) spec.note("Observaciones: "+e.get("observaciones"));
                issuer(spec,unit);
                yield new Origin("eleccion_id",unit,spec);
            }
            default -> throw ApiError.bad("Tipo de documento desconocido.");
        };
    }

    /** Unidad emisora y su cadena de dependencia (unión, misión, distrito), sin la división. */
    private void issuer(Spec spec,long unit) {
        List<String> chain=new ArrayList<>();
        var row=db.row("unidad_organizativa",unit,false);
        Object parent=row.get("padre_id");
        while (parent!=null) {
            var p=db.row("unidad_organizativa",((Number)parent).longValue(),false);
            if (((Number)p.get("nivel")).intValue()<=1) break;
            chain.add(0,(String)p.get("nombre"));
            parent=p.get("padre_id");
        }
        spec.issuer((String)row.get("nombre"),chain);
    }

    private String catalogName(String table,Object code) {
        if (code==null) return "—";
        return db.optional("SELECT nombre FROM "+table+" WHERE codigo=:c",map("c",code))
            .map(r->Objects.toString(r.get("nombre"),code.toString()))
            .orElseGet(()->{ String t=code.toString().replace('_',' ').toLowerCase(Locale.ROOT); return Character.toUpperCase(t.charAt(0))+t.substring(1); });
    }

    private String money(Object amount,Object currency) {
        var value=amount instanceof BigDecimal d?d:new BigDecimal(Objects.toString(amount,"0"));
        var symbols=new java.text.DecimalFormatSymbols(Locale.US);
        String n=new java.text.DecimalFormat("#,##0.00",symbols).format(value);
        return switch(Objects.toString(currency,"")) { case "PEN" -> "S/ "+n; case "USD" -> "US$ "+n; default -> currency+" "+n; };
    }

    private String unitName(long unit) { return (String)db.row("unidad_organizativa",unit,false).get("nombre"); }

    private String fullName(Map<String,Object> member) {
        return (member.get("nombres")+" "+member.get("apellido_paterno")+" "+Objects.toString(member.get("apellido_materno"),"")).strip();
    }
}
