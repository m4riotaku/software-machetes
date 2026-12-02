package pe.edu.unsm.imssdarm.service;

import java.util.List;
import java.util.Map;

public interface CatalogService {
    void active(String table, String column, Object key);
    List<Map<String, Object>> list(String resource, boolean archived, int limit, int offset);
    Map<String, Object> read(String resource, String key);
    Map<String, Object> save(String resource, String key, Map<String, Object> input);
    Map<String, Object> archive(String resource, String key, String reason, boolean restore);
    List<Map<String, Object>> terms(long id);
    Map<String, Object> term(long id, Map<String, Object> body);
    Map<String, Object> archiveTerm(long id, String reason);
}
