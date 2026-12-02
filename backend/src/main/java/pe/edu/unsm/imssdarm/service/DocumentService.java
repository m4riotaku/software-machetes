package pe.edu.unsm.imssdarm.service;

import java.util.Map;
import pe.edu.unsm.imssdarm.dto.Download;

public interface DocumentService {
    Map<String,Object> issue(String type,long reference);
    Download download(long id);
    void voidDocument(long id,String reason);
}
