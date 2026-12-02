package pe.edu.unsm.imssdarm.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import pe.edu.unsm.imssdarm.exception.ApiError;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.*;
import java.util.stream.Collectors;

import static pe.edu.unsm.imssdarm.util.Input.map;

@Repository
@RequiredArgsConstructor
public class Db {
    private final NamedParameterJdbcTemplate jdbc;

    public List<Map<String, Object>> rows(String sql, Map<String, ?> params) {
        List<Map<String, Object>> items = jdbc.queryForList(sql, params);
        for (Map<String, Object> item : items) {
            item.replaceAll((key, value) -> switch (value) {
                case Timestamp ts -> ts.toLocalDateTime();
                case Date date -> date.toLocalDate();
                case null, default -> value;
            });
        }
        return items;
    }

    public Optional<Map<String, Object>> optional(String sql, Map<String, ?> params) {
        return rows(sql, params).stream().findFirst();
    }

    public Map<String, Object> one(String sql, Map<String, ?> params) {
        return optional(sql, params).orElseThrow(() -> ApiError.missing("Registro no encontrado."));
    }

    public Map<String, Object> row(String table, Object id, boolean lock) {
        return one("SELECT * FROM " + table + " WHERE id=:id" + (lock ? " FOR UPDATE" : ""), map("id", id));
    }

    public long count(String sql, Map<String, ?> params) {
        return jdbc.queryForObject(sql, params, Long.class);
    }

    public int execute(String sql, Map<String, ?> params) {
        return jdbc.update(sql, params);
    }

    public long insert(String table, Map<String, ?> fields) {
        var key = new GeneratedKeyHolder();
        jdbc.update(insertSql(table, fields), new MapSqlParameterSource(fields), key);
        return Objects.requireNonNull(key.getKey(), "La inserción requiere un identificador generado.").longValue();
    }

    public void put(String table, Map<String, ?> fields) {
        execute(insertSql(table, fields), fields);
    }

    public int update(String table, Map<String, ?> fields, String where, Map<String, ?> keys) {
        if (fields.isEmpty()) throw ApiError.bad("No hay campos que actualizar.");
        Map<String, Object> bindings = new LinkedHashMap<>(keys);
        fields.forEach((field, value) -> bindings.put("value_" + field, value));
        String assignments = fields.keySet().stream().map(key -> key + "=:value_" + key)
            .collect(Collectors.joining(", "));
        return execute("UPDATE " + table + " SET " + assignments + " WHERE " + where, bindings);
    }

    private String insertSql(String table, Map<String, ?> fields) {
        String parameters = fields.keySet().stream().map(key -> ":" + key).collect(Collectors.joining(", "));
        return "INSERT INTO " + table + "(" + String.join(", ", fields.keySet()) + ") VALUES (" + parameters + ")";
    }

    public static long number(Map<String, ?> row, String key) {
        return ((Number) row.get(key)).longValue();
    }
}
