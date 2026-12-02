package pe.edu.unsm.imssdarm.service;

import pe.edu.unsm.imssdarm.dto.Download;

public interface FilesService {
    long save(long unit,long actor,String filename,String mime,byte[] bytes);
    Download download(long id);
}
