package pe.edu.unsm.imssdarm.service;

import java.util.List;
import java.util.Map;

public interface TransferService {
    List<Map<String,Object>> list(String state,int limit,long after);
    Map<String,Object> read(long id);
    Map<String,Object> create(Map<String,Object> body);
    Map<String,Object> resolve(long id,Map<String,Object> body);
}
