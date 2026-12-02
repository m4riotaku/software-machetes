package pe.edu.unsm.imssdarm.dto;

import org.springframework.core.io.Resource;

public record Download(String filename, String mime, Resource data) {}
