package pe.edu.unsm.imssdarm.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unsm.imssdarm.dto.ApiError;
import pe.edu.unsm.imssdarm.repository.Db;

import static pe.edu.unsm.imssdarm.dto.Input.*;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private record Catalog(String table, String key, String... fields) {}
    private static final Map<String, Catalog> CATALOGS = Map.ofEntries(
        Map.entry("paises", new Catalog("pais", "codigo_iso2", "nombre")),
        Map.entry("idiomas", new Catalog("idioma", "codigo", "nombre")),
        Map.entry("monedas", new Catalog("moneda", "codigo_iso3", "nombre", "decimales")),
        Map.entry("tipos-identificacion", new Catalog("tipo_identificacion", "codigo", "nombre", "descripcion")),
        Map.entry("tipos-institucion", new Catalog("tipo_institucion", "codigo", "nombre", "descripcion")),
        Map.entry("tipos-bien", new Catalog("tipo_bien_patrimonial", "codigo", "nombre", "descripcion")),
        Map.entry("conceptos-aporte", new Catalog("concepto_aporte", "codigo", "nombre", "descripcion")),
        Map.entry("metodos-aporte", new Catalog("metodo_aporte", "codigo", "nombre", "descripcion")),
        Map.entry("indicadores", new Catalog("indicador_misionero", "codigo", "nombre", "unidad_medida", "agregacion")),
        Map.entry("cargos", new Catalog("cargo", "id", "nombre", "tipo", "nivel", "descripcion")),
        Map.entry("ministros", new Catalog("ministro", "id", "nombres", "apellidos", "funcion", "origen", "pais_codigo",
            "pais_documento_codigo", "tipo_documento", "numero_documento"))
    );
    private final Db db;
    private final Access access;

    public void active(String table, String column, Object key) {
        if (db.count("SELECT COUNT(*) FROM " + table + " WHERE " + column + "=:id AND archivado_en IS NULL", map("id", key)) == 0) {
            throw ApiError.bad("El valor seleccionado de " + table + " no está disponible.");
        }
    }

    public List<Map<String, Object>> list(String resource, boolean archived, int limit, int offset) {
        access.some("CATALOGOS", "VER");
        if (archived) access.global("CATALOGOS", "ARCHIVAR");
        var cat = get(resource);
        return db.rows("SELECT * FROM " + cat.table + (archived ? "" : " WHERE archivado_en IS NULL")
            + " ORDER BY " + cat.key + " LIMIT :limit OFFSET :offset", map("limit", limit(limit), "offset", Math.max(offset, 0)));
    }

    public Map<String, Object> read(String resource, String key) {
        access.some("CATALOGOS", "VER");
        var cat = get(resource);
        var row = read(cat, key, false);
        if (row.get("archivado_en") != null) access.global("CATALOGOS", "ARCHIVAR");
        return row;
    }

    @Transactional
    public Map<String, Object> save(String resource, String key, Map<String, Object> input) {
        access.global("CATALOGOS", key == null ? "CREAR" : "EDITAR");
        var cat = get(resource);
        var body = new LinkedHashMap<>(input);
        Object id = key;
        if (key != null) {
            allow(body, cat.fields);
            if (read(cat, key, true).get("archivado_en") != null) throw ApiError.conflict("Restaure el catálogo antes de editarlo.");
        } else if (cat.key.equals("id")) {
            allow(body, cat.fields);
        } else {
            id = text(body, cat.key);
            body.remove(cat.key);
            allow(body, cat.fields);
        }
        if (key == null && !cat.key.equals("id")) body.put(cat.key, id);
        if (key == null && cat.key.equals("id")) id = db.insert(cat.table, body);
        else if (key == null) db.put(cat.table, body);
        else db.update(cat.table, body, cat.key + "=:id", map("id", key));
        access.audit(null, key == null ? "CREAR" : "EDITAR", cat.table.toUpperCase(Locale.ROOT), id);
        return read(cat, id, false);
    }

    @Transactional
    public Map<String, Object> archive(String resource, String key, String reason, boolean restore) {
        access.global("CATALOGOS", restore ? "RESTAURAR" : "ARCHIVAR");
        var cat = get(resource);
        read(cat, key, true);
        db.update(cat.table, archiveFields(reason, restore, access.actor()), cat.key + "=:id", map("id", key));
        access.audit(null, restore ? "RESTAURAR" : "ARCHIVAR", cat.table.toUpperCase(Locale.ROOT), key);
        return read(cat, key, false);
    }

    public List<Map<String, Object>> terms(long id) {
        access.some("CATALOGOS", "VER");
        return db.rows("SELECT * FROM vigencia_ministro WHERE ministro_id=:id AND archivado_en IS NULL ORDER BY fecha_desde DESC", map("id", id));
    }

    @Transactional
    public Map<String, Object> term(long id, Map<String, Object> body) {
        access.global("CATALOGOS", "EDITAR");
        allow(body, "unidad_id", "fecha_desde", "fecha_hasta");
        db.row("ministro", id, true);
        active("ministro", "id", id);
        var start = date(body, "fecha_desde");
        var end = body.get("fecha_hasta") == null ? null : date(body, "fecha_hasta");
        if (db.count("""
            SELECT COUNT(*) FROM vigencia_ministro WHERE ministro_id=:id AND archivado_en IS NULL
            AND fecha_desde<=COALESCE(:end,'9999-12-31') AND COALESCE(fecha_hasta,'9999-12-31')>=:start
            """, map("id", id, "start", start, "end", end)) > 0) throw ApiError.conflict("La vigencia se superpone con otra existente.");
        long term = db.insert("vigencia_ministro", map("ministro_id", id, "unidad_id", body.get("unidad_id"),
            "fecha_desde", start, "fecha_hasta", end));
        access.audit(null, "CREAR", "VIGENCIA_MINISTRO", term);
        return db.row("vigencia_ministro", term, false);
    }

    @Transactional
    public Map<String, Object> archiveTerm(long id, String reason) {
        access.global("CATALOGOS", "ARCHIVAR");
        var term = db.row("vigencia_ministro", id, false);
        db.row("ministro", Db.number(term, "ministro_id"), true);
        db.update("vigencia_ministro", archiveFields(reason, false, access.actor()), "id=:id", map("id", id));
        access.audit(null, "ARCHIVAR", "VIGENCIA_MINISTRO", id);
        return db.row("vigencia_ministro", id, false);
    }

    public static Map<String, Object> archiveFields(String reason, boolean restore, long actor) {
        if (!restore && (reason == null || reason.isBlank())) throw ApiError.bad("Motivo obligatorio.");
        return map("archivado_en", restore ? null : LocalDateTime.now(ZoneOffset.UTC),
            "archivado_por", restore ? null : actor, "motivo_archivo", restore ? null : reason);
    }

    private Catalog get(String resource) {
        Catalog catalog = CATALOGS.get(resource);
        if (catalog == null) throw ApiError.missing("Catálogo no disponible.");
        return catalog;
    }

    private Map<String, Object> read(Catalog cat, Object key, boolean lock) {
        if (cat.key.equals("id")) key = id(map("id", key), "id");
        return db.one("SELECT * FROM " + cat.table + " WHERE " + cat.key + "=:id" + (lock ? " FOR UPDATE" : ""), map("id", key));
    }
}
