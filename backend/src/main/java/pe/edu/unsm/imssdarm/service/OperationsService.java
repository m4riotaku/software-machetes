package pe.edu.unsm.imssdarm.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface OperationsService {
    List<Map<String,Object>> list(String name,Long unit,int limit,long after);
    List<Map<String,Object>> contributions(Long church,java.time.LocalDate from,java.time.LocalDate to,int limit,long after);
    Map<String,Object> read(String name,long id);
    Map<String,Object> simple(String resource,Long id,Map<String,Object> body);
    Map<String,Object> assetMove(long id,Map<String,Object> body);
    Map<String,Object> contribution(Map<String,Object> body,String idempotency);
    Map<String,Object> annul(long id,Map<String,Object> body);
    Map<String,Object> archive(String name,long id,Map<String,Object> body,boolean restore);
    Map<String,Object> scopedRecord(String name,long id,String operation,boolean lock);
    void reserveMonths(long id,long church,String kind,LocalDate start);
}
