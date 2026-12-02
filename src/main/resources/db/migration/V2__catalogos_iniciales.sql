INSERT INTO modulo (codigo,nombre) VALUES
    ('CATALOGOS', 'Catalogos'),
    ('ORGANIZACION', 'Organizacion'),
    ('FELIGRESES', 'Feligreses'),
    ('TRASLADOS', 'Traslados'),
    ('PATRIMONIO', 'Patrimonio'),
    ('APORTES', 'Aportes'),
    ('MISION', 'Mision'),
    ('ELECCIONES', 'Elecciones'),
    ('IMPORTACION', 'Importacion'),
    ('REPORTES', 'Reportes'),
    ('DOCUMENTOS', 'Documentos'),
    ('SEGURIDAD', 'Seguridad')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO accion_permiso (codigo,nombre) VALUES
    ('VER', 'Ver'),
    ('CREAR', 'Crear'),
    ('EDITAR', 'Editar'),
    ('ARCHIVAR', 'Archivar'),
    ('RESTAURAR', 'Restaurar'),
    ('RESOLVER', 'Resolver'),
    ('ANULAR', 'Anular'),
    ('EXPORTAR', 'Exportar')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO pais (codigo_iso2,nombre) VALUES
    ('PE', 'Perú')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO idioma (codigo,nombre) VALUES
    ('es', 'Español')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO moneda (codigo_iso3,nombre,decimales) VALUES
    ('PEN', 'Sol peruano', 2),
    ('USD', 'Dólar estadounidense', 2)
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO tipo_identificacion (codigo,nombre) VALUES
    ('DNI', 'DNI'),
    ('PASAPORTE', 'Pasaporte'),
    ('CE', 'Carné de extranjería'),
    ('OTRO', 'Otro')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO tipo_institucion (codigo,nombre) VALUES
    ('COLEGIO', 'Colegio'),
    ('CENTRO_SALUD', 'Centro de salud'),
    ('OTRA', 'Otra')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO tipo_bien_patrimonial (codigo,nombre) VALUES
    ('INMUEBLE', 'Inmueble'),
    ('MUEBLE', 'Mueble'),
    ('TERRENO', 'Terreno')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO concepto_aporte (codigo,nombre) VALUES
    ('DIEZMO', 'Diezmo'),
    ('OFRENDA', 'Ofrenda')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO metodo_aporte (codigo,nombre) VALUES
    ('EFECTIVO', 'Efectivo'),
    ('TRANSFERENCIA', 'Transferencia')
ON DUPLICATE KEY UPDATE nombre=nombre;

INSERT INTO definicion_reporte (codigo,nombre) VALUES
    ('FELIGRESIA', 'Feligresia'),
    ('MISION_TRIMESTRAL', 'Mision trimestral'),
    ('MISION_SEMESTRAL', 'Mision semestral'),
    ('OFICIALES', 'Oficiales'),
    ('CONDICION', 'Condicion'),
    ('APORTES', 'Aportes')
ON DUPLICATE KEY UPDATE nombre=nombre;
