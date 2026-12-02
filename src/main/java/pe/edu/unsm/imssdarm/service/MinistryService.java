package pe.edu.unsm.imssdarm.service;

import java.util.Map;

public interface MinistryService {
    Map<String,Object> activity(Long id,Map<String,Object> body);
    Map<String,Object> election(Map<String,Object> body);
    Map<String,Object> official(long election,Map<String,Object> body);
    Map<String,Object> endOfficial(long election,long official,Map<String,Object> body);
}
