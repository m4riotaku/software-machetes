package pe.edu.unsm.imssdarm.service.impl;

import pe.edu.unsm.imssdarm.service.*;

import pe.edu.unsm.imssdarm.security.Access;
import pe.edu.unsm.imssdarm.util.TabularFiles;
import pe.edu.unsm.imssdarm.util.LifecycleFields;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pe.edu.unsm.imssdarm.exception.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.util.Input.*;

@Service
@RequiredArgsConstructor
public class ImportServiceImpl implements ImportService {
    private record Template(List<String> columns,List<String> required,String section) {}
    private record RowData(int number,Map<String,Object> data,String error) {}
    private static final Map<String,Template> TEMPLATES=Map.of(
        "FELIGRESES",new Template(List.of("nombres","apellido_paterno","apellido_materno","tipo_documento","numero_documento",
            "pais_documento_codigo","pais_origen_codigo","iglesia_id","fecha_ingreso","fecha_nacimiento","correo"),
            List.of("nombres","apellido_paterno","tipo_documento","numero_documento","pais_documento_codigo","pais_origen_codigo","iglesia_id","fecha_ingreso"),null),
        "CARGOS",new Template(List.of("nombre","tipo","nivel","descripcion"),List.of("nombre","tipo","nivel"),null),
        "IGLESIAS",new Template(List.of("codigo","nombre","padre_id","direccion","departamento","provincia","distrito"),
            List.of("codigo","nombre","padre_id"),null),
        "FAMILIARES",new Template(List.of("feligres_id","parentesco","nombres_completos","fecha_nacimiento","lugar_nacimiento"),
            List.of("feligres_id","parentesco","nombres_completos"),"familiares"),
        "ESTUDIOS",new Template(List.of("feligres_id","institucion","nivel_estudio","profesion_especialidad","estado","anio_inicio","anio_fin"),
            List.of("feligres_id","institucion","nivel_estudio","estado"),"estudios"),
        "EXPERIENCIA_LABORAL",new Template(List.of("feligres_id","institucion","cargo_desempenado","sector","anio_inicio","anio_fin"),
            List.of("feligres_id","institucion","cargo_desempenado","sector","anio_inicio"),"experiencias"),
        "CAPACITACIONES",new Template(List.of("feligres_id","nombre","organizador","fecha_capacitacion","horas"),
            List.of("feligres_id","nombre","organizador","fecha_capacitacion"),"capacitaciones"));
    private final Db db;
    private final Access access;
    private final MemberService members;
    private final CatalogService catalogs;
    private final OrganizationService organization;
    private final FilesService files;
    private final TabularFiles formats;
    private final ObjectMapper mapper;

    @Override
    public byte[] template(String code) {
        access.some("IMPORTACION","CREAR");
        return formats.excel(code,templateDefinition(code).columns,List.of());
    }

    @Transactional
    @Override
    public Map<String,Object> load(String code,long unit,MultipartFile upload) {
        access.require("IMPORTACION","CREAR",unit);
        var template=templateDefinition(code);
        long actor=access.actor();
        if (upload.isEmpty() || upload.getSize()>5L*1024*1024) throw ApiError.bad("Adjunte un Excel de hasta 5 MB.");
        byte[] bytes;
        try { bytes=upload.getBytes(); }
        catch (IOException ex) { throw ApiError.bad("No se pudo leer el archivo."); }
        List<RowData> rows=parse(bytes,template);
        String original=Objects.toString(upload.getOriginalFilename(),"importacion.xlsx").replace('\\','/');
        original=original.substring(original.lastIndexOf('/')+1);
        if (original.isBlank() || original.length()>255) throw ApiError.bad("Nombre de archivo inválido.");
        long file=files.save(unit,actor,original,"application/octet-stream",bytes);
        db.execute("""
            INSERT INTO plantilla_importacion(codigo,nombre) VALUES (:code,:code) ON DUPLICATE KEY UPDATE nombre=nombre
            """,map("code",code));
        long templateId=db.count("SELECT id FROM plantilla_importacion WHERE codigo=:code AND archivado_en IS NULL",map("code",code));
        db.execute("""
            INSERT INTO plantilla_importacion_version(plantilla_id,numero_version,esquema_columnas,registrada_por)
            VALUES (:id,1,:columns,:actor) ON DUPLICATE KEY UPDATE numero_version=numero_version
            """,map("id",templateId,"columns",json(template.columns),"actor",actor));
        long batch=db.insert("lote_importacion",map("plantilla_id",templateId,"version_plantilla",1,
            "archivo_id",file,"unidad_id",unit,"cargado_por",actor));
        int errors=0;
        var seen=new HashSet<String>();
        for (var row:rows) {
            db.put("fila_importacion",map("lote_id",batch,"numero_fila",row.number,"datos",json(row.data)));
            String issue=row.error;
            if (issue==null) try { validate(code,template,unit,row.data,seen); }
            catch(ApiError ex) { issue=ex.getMessage(); }
            if(issue!=null) {
                errors++;
                db.insert("incidencia_importacion",map("lote_id",batch,"numero_fila",row.number,"severidad","ERROR",
                    "codigo","DATO_INVALIDO","mensaje",issue.substring(0,Math.min(issue.length(),500))));
            }
        }
        db.update("lote_importacion",map("estado",errors==0?"VALIDADO":"OBSERVADO","validado_en",LifecycleFields.now(),
            "version_fila",1),"id=:id",map("id",batch));
        access.audit(unit,"VALIDAR","IMPORTACION",batch);
        return map("id",batch,"estado",errors==0?"VALIDADO":"OBSERVADO","filas",rows.size(),"errores",errors,"version_fila",1);
    }

    @Override
    public List<Map<String,Object>> list(int limit,long after) {
        access.some("IMPORTACION","VER");
        var scope=access.scope("IMPORTACION","VER","l.unidad_id");
        var params=scope.bindings();
        params.putAll(map("limit",limit(limit),"after",after,"actorImport",access.actor()));
        return db.rows(scope.cte()+"""
            SELECT l.id,l.unidad_id,l.estado,l.cargado_en,l.version_fila,p.codigo AS tipo
            FROM lote_importacion l JOIN plantilla_importacion p ON p.id=l.plantilla_id
            WHERE l.id>:after AND l.cargado_por=:actorImport AND
            """+scope.clause()+" ORDER BY l.id LIMIT :limit",params);
    }

    @Override
    public Map<String,Object> detail(long id,int limit,int offset) {
        var batch=batch(id,"VER",false);
        batch.put("filas",db.rows("""
            SELECT numero_fila,datos FROM fila_importacion WHERE lote_id=:id ORDER BY numero_fila LIMIT :limit OFFSET :offset
            """,map("id",id,"limit",limit(limit),"offset",Math.max(0,offset))).stream().map(row->
                map("numero_fila",row.get("numero_fila"),"datos",decode(row.get("datos")))).toList());
        batch.put("incidencias",db.rows("""
            SELECT i.numero_fila,i.codigo,i.mensaje,i.severidad FROM incidencia_importacion i JOIN
            (SELECT numero_fila FROM fila_importacion WHERE lote_id=:id ORDER BY numero_fila LIMIT :limit OFFSET :offset) f
            ON f.numero_fila=i.numero_fila WHERE i.lote_id=:id ORDER BY i.numero_fila,i.id
            """,map("id",id,"limit",limit,"offset",Math.max(0,offset))));
        return batch;
    }

    @Transactional
    @Override
    public Map<String,Object> resolve(long id,Map<String,Object> body,boolean cancel) {
        allow(body,"version_fila");
        var batch=batch(id,"RESOLVER",true);
        requireVersion(body,batch);
        long actor=access.actor(),unit=Db.number(batch,"unidad_id");
        String status=(String)batch.get("estado");
        if(Set.of("IMPORTADO","CANCELADO").contains(status)) throw ApiError.conflict("El lote ya se cerró.");
        int count=0;
        if (!cancel) {
            if (!"VALIDADO".equals(status) || db.count("SELECT COUNT(*) FROM incidencia_importacion WHERE lote_id=:id AND severidad='ERROR'",
                    map("id",id))>0) throw ApiError.conflict("El lote tiene errores pendientes.");
            String code=(String)batch.get("tipo");
            var def=templateDefinition(code);
            var seen=new HashSet<String>();
            var rows=db.rows("SELECT datos FROM fila_importacion WHERE lote_id=:id ORDER BY numero_fila",map("id",id));
            for (var item:rows) {
                var row=decode(item.get("datos"));
                validate(code,def,unit,row,seen);
                apply(code,def,row);
                count++;
            }
        }
        var finalState=cancel?"CANCELADO":"IMPORTADO";
        db.execute("UPDATE fila_importacion SET datos=NULL WHERE lote_id=:id",map("id",id));
        db.update("lote_importacion",map("estado",finalState,"cerrado_por",actor,"cerrado_en",LifecycleFields.now(),
            "version_fila",Db.number(batch,"version_fila")+1),"id=:id",map("id",id));
        access.audit(unit,finalState,"IMPORTACION",id);
        return map("id",id,"estado",finalState,"filas_importadas",count);
    }

    private void apply(String code,Template def,Map<String,Object> data) {
        var fields=new LinkedHashMap<>(data);
        switch(code) {
            case "FELIGRESES" -> members.create(fields);
            case "CARGOS" -> catalogs.save("cargos",null,fields);
            case "IGLESIAS" -> {
                fields.put("nivel",5);
                organization.create(fields);
            }
            default -> {
                long member=id(fields,"feligres_id");
                fields.remove("feligres_id");
                members.curriculumSave(member,def.section,null,fields);
            }
        }
    }

    private void validate(String code,Template template,long scope,Map<String,Object> row,Set<String> seen) {
        for (String key:template.required) text(row,key);
        if (row.containsKey("iglesia_id")) {
            long church=id(row,"iglesia_id");
            db.row("iglesia",church,false);
            inScope(scope,church);
        }
        if (row.containsKey("padre_id")) {
            long parent=id(row,"padre_id");
            inScope(scope,parent);
            if (Db.number(db.row("unidad_organizativa",parent,false),"nivel")!=4) throw ApiError.bad("La iglesia depende de un nivel 4.");
        }
        if (row.containsKey("feligres_id")) {
            long member=id(row,"feligres_id");
            inScope(scope,Db.number(db.row("feligres",member,false),"iglesia_id"));
        }
        for (String key:List.of("fecha_ingreso","fecha_nacimiento","fecha_capacitacion")) if (row.containsKey(key)) date(row,key);
        for (String key:List.of("anio_inicio","anio_fin","nivel")) if (row.containsKey(key)) integer(row,key);
        if (row.containsKey("horas") && decimal(row,"horas").signum()<=0) throw ApiError.bad("Las horas deben ser mayores que cero.");
        if (code.equals("FELIGRESES")) {
            String type=code(row,"tipo_documento"),country=text(row,"pais_documento_codigo");
            String number=text(row,"numero_documento").toUpperCase(Locale.ROOT);
            if (!number.matches("[A-Z0-9][A-Z0-9-]{0,39}") || (country.equals("PE") && type.equals("DNI") && !number.matches("[0-9]{8}"))) {
                throw ApiError.bad("Formato de documento inválido.");
            }
            if (row.containsKey("fecha_nacimiento") && date(row,"fecha_nacimiento").isAfter(date(row,"fecha_ingreso"))) {
                throw ApiError.bad("La fecha de nacimiento es posterior al ingreso.");
            }
            catalogs.active("tipo_identificacion","codigo",type);
            catalogs.active("pais","codigo_iso2",country);
            catalogs.active("pais","codigo_iso2",text(row,"pais_origen_codigo"));
            if (!seen.add(country+"|"+type+"|"+number) || db.count("""
                SELECT COUNT(*) FROM feligres WHERE pais_documento_codigo=:country AND tipo_documento=:type AND numero_documento=:number
                """,map("country",country,"type",type,"number",number))>0) throw ApiError.conflict("El documento ya existe.");
        }
        if (code.equals("CARGOS")) {
            choice(row,"tipo","ADMINISTRATIVO","ECLESIASTICO");
            long level=integer(row,"nivel");
            if(level<1 || level>5) throw ApiError.bad("El nivel del cargo debe estar entre 1 y 5.");
        }
        if (code.equals("ESTUDIOS")) choice(row,"estado","EN_CURSO","CONCLUIDO","INCOMPLETO");
    }

    private void inScope(long root,long unit) {
        access.require("IMPORTACION","CREAR",unit);
        if(db.count("""
            WITH RECURSIVE padres AS (
                SELECT id,padre_id FROM unidad_organizativa WHERE id=:unit
                UNION ALL SELECT u.id,u.padre_id FROM unidad_organizativa u JOIN padres p ON p.padre_id=u.id
            ) SELECT COUNT(*) FROM padres WHERE id=:root
            """,map("unit",unit,"root",root))!=1) throw ApiError.denied();
    }

    private List<RowData> parse(byte[] bytes,Template def) {
        try (var book=WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            if(book.getNumberOfSheets()!=1) throw ApiError.bad("Use una sola hoja con la plantilla.");
            var sheet=book.getSheetAt(0);
            if(sheet.getLastRowNum()>2000) throw ApiError.bad("Se admiten hasta 2000 filas por lote.");
            var header=sheet.getRow(0);
            var format=new DataFormatter(Locale.ROOT);
            if(header==null || header.getLastCellNum()!=def.columns.size()) throw ApiError.bad("Las columnas no coinciden con la plantilla.");
            for(int col=0;col<def.columns.size();col++) if(!format.formatCellValue(header.getCell(col)).strip().equals(def.columns.get(col))) {
                throw ApiError.bad("Encabezado inválido en la columna "+(col+1)+".");
            }
            var rows=new ArrayList<RowData>();
            for(int i=1;i<=sheet.getLastRowNum();i++) {
                var row=sheet.getRow(i);
                if(row==null) continue;
                var values=new LinkedHashMap<String,Object>();
                String problem=null;
                for(int col=0;col<Math.max(def.columns.size(),row.getLastCellNum());col++) {
                    Cell cell=row.getCell(col);
                    if(cell==null || cell.getCellType()==CellType.BLANK) continue;
                    if(col>=def.columns.size() || cell.getCellType()==CellType.FORMULA || cell.getCellType()==CellType.ERROR) {
                        problem="Use valores de la plantilla sin fórmulas ni columnas adicionales.";
                        continue;
                    }
                    String key=def.columns.get(col);
                    String value=key.startsWith("fecha_") && cell.getCellType()==CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)
                        ? cell.getLocalDateTimeCellValue().toLocalDate().toString():format.formatCellValue(cell).strip();
                    if(!value.isBlank()) values.put(key,value);
                }
                if(!values.isEmpty() || problem!=null) rows.add(new RowData(i+1,values,problem));
            }
            if(rows.isEmpty()) throw ApiError.bad("El archivo no contiene registros.");
            return rows;
        } catch(ApiError ex) { throw ex; }
        catch(IOException | RuntimeException ex) { throw ApiError.bad("Excel inválido, protegido o ilegible."); }
    }

    private Map<String,Object> batch(long id,String action,boolean lock) {
        var row=db.one("""
            SELECT l.*,p.codigo AS tipo FROM lote_importacion l JOIN plantilla_importacion p ON p.id=l.plantilla_id
            WHERE l.id=:id
            """+(lock?" FOR UPDATE":""),map("id",id));
        access.require("IMPORTACION",action,Db.number(row,"unidad_id"));
        if(Db.number(row,"cargado_por")!=access.actor()) throw ApiError.denied();
        return row;
    }

    private Template templateDefinition(String code) {
        var result=TEMPLATES.get(code);
        if(result==null) throw ApiError.missing("La plantilla no existe.");
        return result;
    }
    private String json(Object data) {
        try { return mapper.writeValueAsString(data); }
        catch(IOException ex) { throw new IllegalStateException("No se pudieron registrar los datos del lote.",ex); }
    }
    private Map<String,Object> decode(Object data) {
        if(data==null) return null;
        try { return mapper.readValue(data.toString(),new TypeReference<>() {}); }
        catch(IOException ex) { throw new IllegalStateException("Datos de lote no legibles.",ex); }
    }
}
