package pe.edu.unsm.imssdarm.service;

import java.util.Map;
import pe.edu.unsm.imssdarm.dto.Download;

public interface ReportService {
    Map<String,Object> preview(String code,Map<String,Object> filters,int limit,long offset);
    Map<String,Object> export(String code,Map<String,Object> body);
    Download download(long id);
}
