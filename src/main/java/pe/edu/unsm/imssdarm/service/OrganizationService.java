package pe.edu.unsm.imssdarm.service;

import java.util.List;
import java.util.Map;

public interface OrganizationService {
    List<Map<String,Object>> list(Integer level, int limit, long after);
    Map<String,Object> read(long id);
    Map<String,Object> history(long id,int limit,long before);
    Map<String,Object> create(Map<String,Object> body);
    Map<String,Object> edit(long id, Map<String,Object> body);
    Map<String,Object> move(long id, Map<String,Object> body);
    Map<String,Object> archive(long id, Map<String,Object> body, boolean restore);
    void translation(long id, String language, Map<String,Object> body);
    void preferences(long id, Map<String,Object> body);
    void requireActive(long id);
}
