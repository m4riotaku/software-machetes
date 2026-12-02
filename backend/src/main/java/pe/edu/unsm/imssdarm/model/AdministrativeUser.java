package pe.edu.unsm.imssdarm.model;

public record AdministrativeUser(
    long id, String nombreUsuario, String nombres, String apellidos,
    String correo, String idiomaCodigo, String fotoReferencia, long versionFila
) {}
