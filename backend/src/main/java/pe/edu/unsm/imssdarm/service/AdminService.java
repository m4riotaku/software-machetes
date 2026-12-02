package pe.edu.unsm.imssdarm.service;

import java.util.List;
import java.util.Map;

public interface AdminService {
    List<Map<String,Object>> users(int limit,long after);
    Map<String,Object> createUser(Map<String,Object> body);
    void reset(long id,String password);
    Map<String,Object> changeUser(long id,Map<String,Object> body);
    void archiveUser(long id,Map<String,Object> body,boolean restore);
    List<Map<String,Object>> assignments(long id);
    Map<String,Object> assign(long id,Map<String,Object> body);
    void revoke(long user,long assignment,String reason);
    List<Map<String,Object>> profiles();
    Map<String,Object> profile(Long id,Map<String,Object> body);
    Map<String,Object> permissions(long profile);
    void permission(long profile,String module,String action,Map<String,Object> body);
    void archiveProfile(long profile,Map<String,Object> body,boolean restore);
    List<Map<String,Object>> audit(Long unit,int limit,long before);
}
