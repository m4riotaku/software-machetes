package pe.edu.unsm.imssdarm.service;

import java.util.List;
import java.util.Map;

public interface MemberService {
    List<Map<String,Object>> list(Long church,String search,String situation,String condition,int limit,long after);
    Map<String,Object> read(long id);
    Map<String,Object> create(Map<String,Object> body);
    Map<String,Object> edit(long id,Map<String,Object> body);
    Map<String,Object> situation(long id,Map<String,Object> body);
    Map<String,Object> baptize(long id,Map<String,Object> body);
    Map<String,Object> history(long id);
    List<Map<String,Object>> curriculum(long id,String type,boolean archives);
    Map<String,Object> curriculumSave(long id,String type,Long item,Map<String,Object> body);
    void curriculumArchive(long id,String type,long item,String reason,boolean restore);
    Map<String,Object> member(long id,String action,boolean lock);
}
