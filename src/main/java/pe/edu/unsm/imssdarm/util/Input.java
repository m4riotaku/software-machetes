package pe.edu.unsm.imssdarm.util;

import pe.edu.unsm.imssdarm.exception.ApiError;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

public final class Input {
    private Input() {}

    public static void allow(Map<String, ?> body, String... keys) {
        Set<String> allowed = Set.of(keys);
        for (String key : body.keySet()) {
            if (!allowed.contains(key)) throw ApiError.bad("Campo no admitido: " + key);
        }
    }

    public static String text(Map<String, ?> body, String key) {
        Object raw = body.get(key);
        if (!(raw instanceof String value) || value.isBlank()) throw ApiError.bad("Campo de texto obligatorio: " + key);
        return value.strip();
    }

    public static String optionalText(Map<String, ?> body, String key) {
        return body.get(key) == null ? null : text(body, key);
    }

    public static long id(Map<String, ?> body, String key) {
        long value = integer(body, key);
        if (value <= 0) throw ApiError.bad("Identificador inválido: " + key);
        return value;
    }

    public static long integer(Map<String, ?> body, String key) {
        try {
            Object raw = body.get(key);
            if (!(raw instanceof Number) && !(raw instanceof String)) throw new NumberFormatException();
            return new BigDecimal(raw.toString()).longValueExact();
        } catch (ArithmeticException | NumberFormatException ex) {
            throw ApiError.bad("Debe ser un entero: " + key);
        }
    }

    public static BigDecimal decimal(Map<String, ?> body, String key) {
        try {
            return new BigDecimal(Objects.toString(body.get(key), ""));
        } catch (NumberFormatException ex) {
            throw ApiError.bad("Número inválido: " + key);
        }
    }

    public static LocalDate date(Map<String, ?> body, String key) {
        try { return LocalDate.parse(text(body, key)); }
        catch (java.time.DateTimeException ex) { throw ApiError.bad("Use YYYY-MM-DD en " + key); }
    }

    public static LocalDateTime dateTime(Map<String, ?> body, String key) {
        try { return LocalDateTime.parse(text(body, key)); }
        catch (java.time.DateTimeException ex) { throw ApiError.bad("Use ISO 8601 en UTC en " + key); }
    }

    public static String code(Map<String, ?> body, String key) {
        String value = text(body, key).toUpperCase(Locale.ROOT);
        if (!value.matches("[A-Z][A-Z0-9_]{0,59}")) throw ApiError.bad("Código inválido: " + key);
        return value;
    }

    public static String choice(Map<String, ?> body, String key, String... choices) {
        String value = code(body, key);
        if (!Set.of(choices).contains(value)) throw ApiError.bad("Valor inválido: " + key);
        return value;
    }

    public static void requireVersion(Map<String, ?> body, Map<String, ?> row) {
        if (integer(body, "version_fila") != ((Number) row.get("version_fila")).longValue()) {
            throw ApiError.conflict("El registro cambió. Vuelva a consultarlo antes de guardar.");
        }
    }

    public static Map<String, Object> map(Object... pairs) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) result.put((String) pairs[i], pairs[i + 1]);
        return result;
    }

    public static Map<String, Object> pick(Map<String, ?> src, String... keys) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (String key : keys) if (src.containsKey(key)) result.put(key, src.get(key));
        return result;
    }

    public static List<Long> ids(Map<String, ?> body, String key, int max) {
        if (!(body.get(key) instanceof List<?> values) || values.isEmpty() || values.size() > max) {
            throw ApiError.bad("Lista obligatoria (máximo " + max + "): " + key);
        }
        List<Long> result = values.stream().map(item -> id(map(key, item), key)).toList();
        if (new HashSet<>(result).size() != result.size()) throw ApiError.bad("Identificadores duplicados: " + key);
        return result;
    }

    public static int limit(int limit) {
        if (limit < 1 || limit > 200) throw ApiError.bad("limite debe estar entre 1 y 200.");
        return limit;
    }

    public static String[] concat(String[] base,String... extra) {
        var names = Arrays.copyOf(base,base.length+extra.length);
        System.arraycopy(extra,0,names,base.length,extra.length);
        return names;
    }
}
