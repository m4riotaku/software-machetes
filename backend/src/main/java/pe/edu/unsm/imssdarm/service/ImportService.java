package pe.edu.unsm.imssdarm.service;

import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface ImportService {
    byte[] template(String code);
    Map<String,Object> load(String code,long unit,MultipartFile upload);
    List<Map<String,Object>> list(int limit,long after);
    Map<String,Object> detail(long id,int limit,int offset);
    Map<String,Object> resolve(long id,Map<String,Object> body,boolean cancel);
}
