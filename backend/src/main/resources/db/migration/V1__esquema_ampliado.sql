-- IMSSDARM | Versión ampliada del esquema para MySQL 8.4 LTS e InnoDB.
-- Instalación inicial sobre una base vacía. Los datos de un esquema anterior
-- requieren una migración específica. Usar utf8mb4 y conexiones en UTC.
-- Alcance funcional del Informe_de_Avance_Grupo_5_UNSM.pdf y el frontend SISTEMA IGLESIA 2.
-- Manual oficial de MySQL 8.4
-- https://dev.mysql.com/doc/refman/8.4/en/create-table-check-constraints.html
-- https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html
-- https://dev.mysql.com/doc/refman/8.4/en/create-table-generated-columns.html
-- https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html
-- https://dev.mysql.com/doc/refman/8.4/en/roles.html

-- Inicializar catálogos, jerarquía, perfil, permisos, cuenta y asignación desde
-- la aplicación. Los códigos reservados DNI, CE, PASAPORTE y OTRO identifican
-- documentos y DIEZMO y OFRENDA identifican conceptos de aportes del frontend.
-- Los catálogos extensibles vinculan los códigos admitidos por claves foráneas.
-- La cuenta de la aplicación requiere permisos por tabla. Reservar DELETE para
-- las reservas de traslado y actividad descritas, y para las tareas de retención
-- autorizadas. La bitácora requiere INSERT y las consultas autorizadas requieren
-- SELECT. El archivado y la restauración de datos mutables se hacen por UPDATE.
-- El backend aplica el aislamiento por jurisdicción en todas las operaciones,
-- escribe la bitácora con los cambios de negocio y aumenta version_fila al
-- guardar ediciones comprobando la versión anterior en el mismo UPDATE.
-- Los adjuntos se guardan en almacenamiento privado. La BD guarda su metadata.


-- RQ-MAN | Catálogos y jerarquía institucional

-- Tipos de documento de identidad

CREATE TABLE tipo_identificacion (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    descripcion VARCHAR(255),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    UNIQUE KEY uq_tipo_identificacion_nombre (nombre),
    CONSTRAINT ck_tipo_identificacion_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_tipo_identificacion_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_tipo_identificacion_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Categorías de instituciones

CREATE TABLE tipo_institucion (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    descripcion VARCHAR(255),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    UNIQUE KEY uq_tipo_institucion_nombre (nombre),
    CONSTRAINT ck_tipo_institucion_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_tipo_institucion_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_tipo_institucion_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Clases de bienes patrimoniales

CREATE TABLE tipo_bien_patrimonial (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    descripcion VARCHAR(255),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    UNIQUE KEY uq_tipo_bien_patrimonial_nombre (nombre),
    CONSTRAINT ck_tipo_bien_patrimonial_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_tipo_bien_patrimonial_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_tipo_bien_patrimonial_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Conceptos de aportes y donaciones

CREATE TABLE concepto_aporte (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    descripcion VARCHAR(255),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    UNIQUE KEY uq_concepto_aporte_nombre (nombre),
    CONSTRAINT ck_concepto_aporte_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_concepto_aporte_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_concepto_aporte_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Medios de pago

CREATE TABLE metodo_aporte (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    descripcion VARCHAR(255),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    UNIQUE KEY uq_metodo_aporte_nombre (nombre),
    CONSTRAINT ck_metodo_aporte_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_metodo_aporte_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_metodo_aporte_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE moneda (
    codigo_iso3 CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    decimales TINYINT UNSIGNED NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo_iso3),
    CONSTRAINT ck_moneda_codigo CHECK (REGEXP_LIKE(codigo_iso3, '^[A-Z]{3}$', 'c')),
    CONSTRAINT ck_moneda_decimales CHECK (decimales BETWEEN 0 AND 4),
    CONSTRAINT ck_moneda_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_moneda_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE motivo_situacion (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    situacion ENUM('ALTA', 'BAJA') NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo, situacion),
    UNIQUE KEY uq_motivo_situacion_nombre (situacion, nombre),
    CONSTRAINT ck_motivo_situacion_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_motivo_situacion_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_motivo_situacion_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE pais (
    codigo_iso2 CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo_iso2),
    CONSTRAINT ck_pais_codigo CHECK (REGEXP_LIKE(codigo_iso2, '^[A-Z]{2}$', 'c')),
    CONSTRAINT ck_pais_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_pais_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE idioma (
    codigo VARCHAR(35) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    activo TINYINT UNSIGNED GENERATED ALWAYS AS (IF(archivado_en IS NULL, 1, 0)) STORED,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    CONSTRAINT ck_idioma_codigo CHECK (
        REGEXP_LIKE(codigo, '^[A-Za-z]{2,8}(-[A-Za-z0-9]{1,8})*$', 'c')
    ),
    CONSTRAINT ck_idioma_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_idioma_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Nivel 1 División, 2 País, 3 Unión, 4 Asociación o Distrito Misionero, 5 Iglesia.
-- Cada padre pertenece al nivel inmediatamente superior. El país de una iglesia
-- se obtiene siguiendo la jerarquía, igual que su unión y asociación o distrito.

CREATE TABLE unidad_organizativa (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(40) NOT NULL,
    nombre VARCHAR(160) NOT NULL,
    nivel TINYINT UNSIGNED NOT NULL,
    padre_id BIGINT UNSIGNED,
    nivel_padre TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN nivel BETWEEN 2 AND 5 THEN nivel - 1 END
    ) STORED,
    alcance_nombre BIGINT UNSIGNED GENERATED ALWAYS AS (COALESCE(padre_id, 0)) VIRTUAL,
    pais_codigo CHAR(2) CHARACTER SET ascii COLLATE ascii_bin,
    tipo_nivel_cuatro ENUM('ASOCIACION', 'DISTRITO_MISIONERO'),
    descripcion TEXT,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_unidad_codigo (codigo),
    UNIQUE KEY uq_unidad_id_nivel (id, nivel),
    UNIQUE KEY uq_unidad_nombre_ambito (alcance_nombre, nombre),
    UNIQUE KEY uq_unidad_pais_por_division (padre_id, pais_codigo),
    KEY ix_unidad_padre (padre_id, nivel_padre),
    CONSTRAINT fk_unidad_padre FOREIGN KEY (padre_id, nivel_padre)
        REFERENCES unidad_organizativa (id, nivel),
    CONSTRAINT fk_unidad_pais FOREIGN KEY (pais_codigo) REFERENCES pais (codigo_iso2),
    CONSTRAINT ck_unidad_codigo CHECK (CHAR_LENGTH(TRIM(codigo)) > 0),
    CONSTRAINT ck_unidad_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_unidad_jerarquia CHECK (
        (nivel = 1 AND padre_id IS NULL)
        OR (nivel BETWEEN 2 AND 5 AND padre_id IS NOT NULL)
    ),
    CONSTRAINT ck_unidad_pais_por_nivel CHECK (
        (nivel = 2 AND pais_codigo IS NOT NULL)
        OR (nivel <> 2 AND pais_codigo IS NULL)
    ),
    CONSTRAINT ck_unidad_tipo_nivel_cuatro CHECK (
        tipo_nivel_cuatro IS NULL OR nivel = 4
    ),
    CONSTRAINT ck_unidad_archivo_nivel CHECK (nivel <> 5 OR archivado_en IS NULL),
    CONSTRAINT ck_unidad_organizativa_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE unidad_traduccion (
    unidad_id BIGINT UNSIGNED NOT NULL,
    idioma_codigo VARCHAR(35) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(160) NOT NULL,
    descripcion TEXT,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (unidad_id, idioma_codigo),
    CONSTRAINT fk_unidad_trad_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_unidad_trad_idioma FOREIGN KEY (idioma_codigo) REFERENCES idioma (codigo),
    CONSTRAINT ck_unidad_trad_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_unidad_traduccion_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- RQ-SEG | Autorización por perfiles y jurisdicciones.
-- identidad_auth corresponde al identificador estable de la cuenta del servidor.
-- El servidor autentica y gestiona credenciales, tokens y sesiones.
-- Para obtener permisos efectivos, combinar las asignaciones vigentes de una
-- cuenta activa con perfiles, módulo, acción y autorización sin archivar.
-- La unidad de la operación debe coincidir con la unidad asignada o descender
-- de ella cuando incluye_descendientes = 1. Verificar el árbol y sus bajas.

CREATE TABLE perfil (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(255),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uq_perfil_nombre (nombre),
    CONSTRAINT ck_perfil_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_perfil_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE modulo (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    UNIQUE KEY uq_modulo_nombre (nombre),
    CONSTRAINT ck_modulo_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_modulo_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_modulo_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Códigos de catálogo alineados con las acciones implementadas en la aplicación.

CREATE TABLE accion_permiso (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    UNIQUE KEY uq_accion_permiso_nombre (nombre),
    CONSTRAINT ck_accion_permiso_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_accion_permiso_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_accion_permiso_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE perfil_permiso (
    perfil_id BIGINT UNSIGNED NOT NULL,
    modulo_codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    accion VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (perfil_id, modulo_codigo, accion),
    CONSTRAINT fk_perfil_permiso_perfil FOREIGN KEY (perfil_id) REFERENCES perfil (id),
    CONSTRAINT fk_perfil_permiso_modulo FOREIGN KEY (modulo_codigo) REFERENCES modulo (codigo),
    CONSTRAINT fk_perfil_permiso_accion FOREIGN KEY (accion) REFERENCES accion_permiso (codigo),
    CONSTRAINT ck_perfil_permiso_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE usuario_administrativo (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    identidad_auth VARCHAR(255) COLLATE utf8mb4_0900_bin NOT NULL,
    nombre_usuario VARCHAR(80) COLLATE utf8mb4_0900_as_ci NOT NULL,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(150) NOT NULL,
    correo VARCHAR(254),
    foto_referencia VARCHAR(500),
    idioma_codigo VARCHAR(35) CHARACTER SET ascii COLLATE ascii_general_ci,
    activo TINYINT UNSIGNED GENERATED ALWAYS AS (IF(archivado_en IS NULL, 1, 0)) STORED,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_usuario_identidad (identidad_auth),
    UNIQUE KEY uq_usuario_nombre (nombre_usuario),
    CONSTRAINT fk_usuario_idioma FOREIGN KEY (idioma_codigo) REFERENCES idioma (codigo),
    CONSTRAINT ck_usuario_identidad CHECK (CHAR_LENGTH(TRIM(identidad_auth)) > 0),
    CONSTRAINT ck_usuario_nombre CHECK (CHAR_LENGTH(TRIM(nombre_usuario)) > 0),
    CONSTRAINT ck_usuario_datos CHECK (
        CHAR_LENGTH(TRIM(nombres)) > 0 AND CHAR_LENGTH(TRIM(apellidos)) > 0
    ),
    CONSTRAINT ck_usuario_administrativo_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Se conserva cada asignación revocada. Para crear una nueva vigencia para el
-- mismo perfil y unidad, revocar la asignación anterior y crear otra.
-- asignado_por admite NULL para el aprovisionamiento inicial del sistema.

CREATE TABLE usuario_asignacion_perfil (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT UNSIGNED NOT NULL,
    perfil_id BIGINT UNSIGNED NOT NULL,
    unidad_id BIGINT UNSIGNED NOT NULL,
    incluye_descendientes BOOLEAN NOT NULL DEFAULT TRUE,
    asignado_por BIGINT UNSIGNED,
    asignado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    vigente_desde DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    vigente_hasta DATETIME(6),
    revocado_en DATETIME(6),
    revocado_por BIGINT UNSIGNED,
    motivo_revocacion VARCHAR(500),
    sin_revocar TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN revocado_en IS NULL THEN 1 END
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_asignacion_sin_revocar (usuario_id, unidad_id, perfil_id, sin_revocar),
    KEY ix_asignacion_usuario_vigencia (usuario_id, revocado_en, vigente_desde, vigente_hasta),
    KEY ix_asignacion_unidad_perfil (unidad_id, perfil_id, revocado_en),
    CONSTRAINT fk_asignacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_asignacion_perfil FOREIGN KEY (perfil_id) REFERENCES perfil (id),
    CONSTRAINT fk_asignacion_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_asignacion_autor FOREIGN KEY (asignado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_asignacion_revocacion FOREIGN KEY (revocado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_asignacion_descendientes CHECK (incluye_descendientes IN (0, 1)),
    CONSTRAINT ck_asignacion_vigencia CHECK (vigente_hasta IS NULL OR vigente_hasta > vigente_desde),
    CONSTRAINT ck_asignacion_revocacion CHECK (
        (revocado_en IS NULL AND revocado_por IS NULL AND motivo_revocacion IS NULL)
        OR (revocado_en IS NOT NULL AND revocado_en >= asignado_en AND revocado_por IS NOT NULL
            AND motivo_revocacion IS NOT NULL AND CHAR_LENGTH(TRIM(motivo_revocacion)) > 0)
    )
) ENGINE = InnoDB;

-- Vigencias de la relación entre una unidad y su superior. Para reorganizar,
-- bloquear la unidad y cerrar la vigencia actual, insertar la nueva y actualizar
-- padre_id en la misma transacción. Los intervalos usan fin exclusivo.
-- El backend verifica continuidad y ausencia de traslape antes de guardar.
-- El registro inicial de la jerarquía puede tener un responsable nulo.

CREATE TABLE unidad_dependencia (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    unidad_id BIGINT UNSIGNED NOT NULL,
    nivel TINYINT UNSIGNED NOT NULL,
    padre_id BIGINT UNSIGNED NOT NULL,
    nivel_padre TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN nivel BETWEEN 2 AND 5 THEN nivel - 1 END
    ) STORED,
    vigente_desde DATETIME(6) NOT NULL,
    vigente_hasta DATETIME(6),
    motivo VARCHAR(500) NOT NULL,
    registrado_por BIGINT UNSIGNED,
    abierto TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN vigente_hasta IS NULL THEN 1 END
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_dependencia_unidad_abierta (unidad_id, abierto),
    UNIQUE KEY uq_dependencia_unidad_inicio (unidad_id, vigente_desde),
    KEY ix_dependencia_padre_periodo (padre_id, vigente_desde, vigente_hasta),
    CONSTRAINT fk_dependencia_unidad FOREIGN KEY (unidad_id, nivel)
        REFERENCES unidad_organizativa (id, nivel),
    CONSTRAINT fk_dependencia_padre FOREIGN KEY (padre_id, nivel_padre)
        REFERENCES unidad_organizativa (id, nivel),
    CONSTRAINT fk_dependencia_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_dependencia_nivel CHECK (nivel BETWEEN 2 AND 5),
    CONSTRAINT ck_dependencia_intervalo CHECK (vigente_hasta IS NULL OR vigente_hasta > vigente_desde),
    CONSTRAINT ck_dependencia_motivo CHECK (CHAR_LENGTH(TRIM(motivo)) > 0)
) ENGINE = InnoDB;

-- Preferencias locales. Cada valor nulo se hereda de la unidad superior o del
-- valor de sistema si ninguna unidad lo define. El backend valida los nombres
-- de zona horaria frente al catálogo IANA y conserva los instantes en UTC.

CREATE TABLE configuracion_unidad (
    unidad_id BIGINT UNSIGNED NOT NULL,
    zona_horaria_iana VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin,
    idioma_codigo VARCHAR(35) CHARACTER SET ascii COLLATE ascii_general_ci,
    moneda_codigo CHAR(3) CHARACTER SET ascii COLLATE ascii_bin,
    actualizado_por BIGINT UNSIGNED NOT NULL,
    actualizado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (unidad_id),
    CONSTRAINT fk_config_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_config_idioma FOREIGN KEY (idioma_codigo) REFERENCES idioma (codigo),
    CONSTRAINT fk_config_moneda FOREIGN KEY (moneda_codigo) REFERENCES moneda (codigo_iso3),
    CONSTRAINT fk_config_usuario FOREIGN KEY (actualizado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_config_zona CHECK (zona_horaria_iana IS NULL OR CHAR_LENGTH(TRIM(zona_horaria_iana)) > 0)
) ENGINE = InnoDB;

-- RQ-MAN-07 / RQ-PAT | La baja conserva la iglesia y registra la fecha, el motivo
-- y el responsable. Las claves foráneas condicionales bloquean la baja mientras
-- existan feligreses en alta, bienes pendientes de resolver o traslados pendientes.

CREATE TABLE iglesia (
    id BIGINT UNSIGNED NOT NULL,
    nivel TINYINT UNSIGNED GENERATED ALWAYS AS (5) STORED,
    direccion VARCHAR(255),
    departamento VARCHAR(120),
    provincia VARCHAR(120),
    distrito VARCHAR(120),
    zona_misionera VARCHAR(120),
    creada_por BIGINT UNSIGNED NOT NULL,
    creada_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    fecha_baja DATE,
    motivo_baja VARCHAR(500),
    baja_por BIGINT UNSIGNED,
    baja_registrada_en DATETIME(6),
    activa TINYINT UNSIGNED GENERATED ALWAYS AS (IF(fecha_baja IS NULL, 1, 0)) STORED,
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_iglesia_id_activa (id, activa),
    CONSTRAINT fk_iglesia_unidad FOREIGN KEY (id, nivel) REFERENCES unidad_organizativa (id, nivel),
    CONSTRAINT fk_iglesia_creada_por FOREIGN KEY (creada_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_iglesia_baja_por FOREIGN KEY (baja_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_iglesia_baja CHECK (
        (fecha_baja IS NULL AND motivo_baja IS NULL AND baja_por IS NULL AND baja_registrada_en IS NULL)
        OR (fecha_baja IS NOT NULL AND motivo_baja IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_baja)) > 0
            AND baja_por IS NOT NULL AND baja_registrada_en IS NOT NULL)
    )
) ENGINE = InnoDB;

CREATE TABLE cargo (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(140) NOT NULL,
    tipo ENUM('ADMINISTRATIVO', 'ECLESIASTICO') NOT NULL,
    nivel TINYINT UNSIGNED NOT NULL,
    descripcion TEXT,
    activo TINYINT UNSIGNED GENERATED ALWAYS AS (IF(archivado_en IS NULL, 1, 0)) STORED,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uq_cargo_tipo_nivel_nombre (tipo, nivel, nombre),
    UNIQUE KEY uq_cargo_id_nivel (id, nivel),
    CONSTRAINT ck_cargo_nivel CHECK (nivel BETWEEN 1 AND 5),
    CONSTRAINT ck_cargo_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_cargo_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE institucion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    unidad_id BIGINT UNSIGNED NOT NULL,
    nombre VARCHAR(160) NOT NULL,
    tipo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    direccion VARCHAR(255),
    descripcion TEXT,
    activa TINYINT UNSIGNED GENERATED ALWAYS AS (IF(archivado_en IS NULL, 1, 0)) STORED,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uq_institucion_nombre_unidad (unidad_id, nombre),
    CONSTRAINT fk_institucion_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_institucion_tipo FOREIGN KEY (tipo) REFERENCES tipo_institucion (codigo),
    CONSTRAINT ck_institucion_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_institucion_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- RQ-PEX | Pastores y ancianos. El documento del ministro es opcional.

CREATE TABLE ministro (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(150) NOT NULL,
    origen ENUM('INTERNO', 'EXTERNO') NOT NULL,
    funcion ENUM('PASTOR', 'ANCIANO', 'PASTOR_INVITADO') NOT NULL,
    pais_codigo CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    pais_documento_codigo CHAR(2) CHARACTER SET ascii COLLATE ascii_bin,
    tipo_documento VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci,
    numero_documento VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci,
    activo TINYINT UNSIGNED GENERATED ALWAYS AS (IF(archivado_en IS NULL, 1, 0)) STORED,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uq_ministro_id_origen (id, origen),
    UNIQUE KEY uq_ministro_documento (pais_documento_codigo, tipo_documento, numero_documento),
    KEY ix_ministro_busqueda (origen, activo, apellidos, nombres),
    CONSTRAINT fk_ministro_pais FOREIGN KEY (pais_codigo) REFERENCES pais (codigo_iso2),
    CONSTRAINT fk_ministro_pais_documento FOREIGN KEY (pais_documento_codigo) REFERENCES pais (codigo_iso2),
    CONSTRAINT ck_ministro_nombres CHECK (
        CHAR_LENGTH(TRIM(nombres)) > 0 AND CHAR_LENGTH(TRIM(apellidos)) > 0
    ),
    CONSTRAINT ck_ministro_documento CHECK (
        (pais_documento_codigo IS NULL AND tipo_documento IS NULL AND numero_documento IS NULL)
        OR (pais_documento_codigo IS NOT NULL AND tipo_documento IS NOT NULL AND numero_documento IS NOT NULL
            AND REGEXP_LIKE(numero_documento, '^[A-Z0-9][A-Z0-9-]{0,39}$', 'c'))
    ),
    CONSTRAINT fk_ministro_tipo_documento FOREIGN KEY (tipo_documento) REFERENCES tipo_identificacion (codigo),
    CONSTRAINT ck_ministro_dni_peru CHECK (
        pais_documento_codigo <> 'PE' OR tipo_documento <> 'DNI'
        OR REGEXP_LIKE(numero_documento, '^[0-9]{8}$', 'c')
    ),
    CONSTRAINT ck_ministro_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE vigencia_ministro (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ministro_id BIGINT UNSIGNED NOT NULL,
    unidad_id BIGINT UNSIGNED,
    fecha_desde DATE NOT NULL,
    fecha_hasta DATE,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uq_vigencia_id_ministro (id, ministro_id),
    UNIQUE KEY uq_vigencia_ministro_inicio (ministro_id, fecha_desde),
    CONSTRAINT fk_vigencia_ministro FOREIGN KEY (ministro_id) REFERENCES ministro (id),
    CONSTRAINT fk_vigencia_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT ck_vigencia_periodo CHECK (fecha_hasta IS NULL OR fecha_hasta >= fecha_desde),
    CONSTRAINT ck_vigencia_ministro_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- RQ-ASO / RQ-CUR | La ficha inicia en ALTA. La condición es BAUTIZADO si existe
-- su bautismo y ESCUELA_SABATICA en caso contrario. Para una fecha de corte,
-- tener en cuenta la fecha del bautismo, el ingreso y los movimientos históricos.
-- El registro inicial conserva la iglesia de ingreso aunque la actual cambie.

CREATE TABLE feligres (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    nombres VARCHAR(100) NOT NULL,
    apellido_paterno VARCHAR(100) NOT NULL,
    apellido_materno VARCHAR(100),
    tipo_documento VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    numero_documento VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    pais_documento_codigo CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    pais_origen_codigo CHAR(2) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    fecha_nacimiento DATE,
    telefono VARCHAR(40),
    direccion VARCHAR(255),
    correo VARCHAR(254),
    menor_al_registro BOOLEAN NOT NULL DEFAULT FALSE,
    apoderado_nombre VARCHAR(200),
    apoderado_documento VARCHAR(40),
    iglesia_id BIGINT UNSIGNED NOT NULL,
    situacion ENUM('ALTA', 'BAJA') NOT NULL DEFAULT 'ALTA',
    requiere_iglesia_activa TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN situacion = 'ALTA' THEN 1 END
    ) STORED,
    iglesia_ingreso_id BIGINT UNSIGNED NOT NULL,
    fecha_ingreso DATE NOT NULL,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_feligres_id_iglesia_situacion (id, iglesia_id, situacion),
    UNIQUE KEY uq_feligres_documento (pais_documento_codigo, tipo_documento, numero_documento),
    KEY ix_feligres_documento_numero (numero_documento),
    KEY ix_feligres_nombre (apellido_paterno, apellido_materno, nombres),
    KEY ix_feligres_iglesia_situacion (iglesia_id, situacion),
    KEY ix_feligres_ingreso (iglesia_ingreso_id, fecha_ingreso),
    CONSTRAINT fk_feligres_pais_doc FOREIGN KEY (pais_documento_codigo) REFERENCES pais (codigo_iso2),
    CONSTRAINT fk_feligres_pais_origen FOREIGN KEY (pais_origen_codigo) REFERENCES pais (codigo_iso2),
    CONSTRAINT fk_feligres_iglesia FOREIGN KEY (iglesia_id) REFERENCES iglesia (id),
    CONSTRAINT fk_feligres_iglesia_activa FOREIGN KEY (iglesia_id, requiere_iglesia_activa)
        REFERENCES iglesia (id, activa),
    CONSTRAINT fk_feligres_iglesia_ingreso FOREIGN KEY (iglesia_ingreso_id) REFERENCES iglesia (id),
    CONSTRAINT fk_feligres_registrado_por FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_feligres_nombres CHECK (
        CHAR_LENGTH(TRIM(nombres)) > 0 AND CHAR_LENGTH(TRIM(apellido_paterno)) > 0
    ),
    CONSTRAINT ck_feligres_documento CHECK (
        REGEXP_LIKE(numero_documento, '^[A-Z0-9][A-Z0-9-]{0,39}$', 'c')
    ),
    CONSTRAINT fk_feligres_tipo_documento FOREIGN KEY (tipo_documento) REFERENCES tipo_identificacion (codigo),
    CONSTRAINT ck_feligres_dni_peru CHECK (
        pais_documento_codigo <> 'PE' OR tipo_documento <> 'DNI'
        OR REGEXP_LIKE(numero_documento, '^[0-9]{8}$', 'c')
    ),
    CONSTRAINT ck_feligres_nacimiento CHECK (fecha_nacimiento IS NULL OR fecha_nacimiento <= fecha_ingreso),
    CONSTRAINT ck_feligres_menor CHECK (
        menor_al_registro IN (0, 1)
        AND (menor_al_registro = 0 OR
            (apoderado_nombre IS NOT NULL AND CHAR_LENGTH(TRIM(apoderado_nombre)) > 0))
    ),
    CONSTRAINT ck_feligres_apoderado_doc CHECK (
        apoderado_documento IS NULL OR
        (apoderado_nombre IS NOT NULL AND CHAR_LENGTH(TRIM(apoderado_nombre)) > 0
            AND CHAR_LENGTH(TRIM(apoderado_documento)) > 0)
    )
) ENGINE = InnoDB;

-- Registrar bautismo y emitir el certificado a partir de este registro.
-- Para un ministro interno el servidor verifica que la fecha caiga dentro
-- de la vigencia elegida, incluso si registra hoy un bautismo histórico.

CREATE TABLE bautismo (
    feligres_id BIGINT UNSIGNED NOT NULL,
    fecha_bautismo DATE NOT NULL,
    ministro_id BIGINT UNSIGNED NOT NULL,
    ministro_origen ENUM('INTERNO', 'EXTERNO') NOT NULL,
    vigencia_ministro_id BIGINT UNSIGNED,
    iglesia_bautismo_id BIGINT UNSIGNED,
    lugar_bautismo VARCHAR(200),
    observaciones TEXT,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (feligres_id),
    KEY ix_bautismo_periodo (iglesia_bautismo_id, fecha_bautismo),
    CONSTRAINT fk_bautismo_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT fk_bautismo_ministro FOREIGN KEY (ministro_id, ministro_origen)
        REFERENCES ministro (id, origen),
    CONSTRAINT fk_bautismo_vigencia FOREIGN KEY (vigencia_ministro_id, ministro_id)
        REFERENCES vigencia_ministro (id, ministro_id),
    CONSTRAINT fk_bautismo_iglesia FOREIGN KEY (iglesia_bautismo_id) REFERENCES iglesia (id),
    CONSTRAINT fk_bautismo_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_bautismo_vigencia_interno CHECK (
        ministro_origen = 'EXTERNO' OR vigencia_ministro_id IS NOT NULL
    ),
    CONSTRAINT ck_bautismo_lugar CHECK (
        iglesia_bautismo_id IS NOT NULL
        OR (lugar_bautismo IS NOT NULL AND CHAR_LENGTH(TRIM(lugar_bautismo)) > 0)
    )
) ENGINE = InnoDB;

-- Al dar de baja o reincorporar, actualizar la ficha y guardar el movimiento
-- en la misma transacción, bloqueando primero la fila del feligrés.

CREATE TABLE movimiento_situacion_feligres (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    feligres_id BIGINT UNSIGNED NOT NULL,
    iglesia_id BIGINT UNSIGNED NOT NULL,
    situacion_anterior ENUM('ALTA', 'BAJA') NOT NULL,
    situacion_nueva ENUM('ALTA', 'BAJA') NOT NULL,
    fecha_movimiento DATE NOT NULL,
    motivo_codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci,
    motivo VARCHAR(500) NOT NULL,
    observaciones TEXT,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_mov_sit_feligres_fecha (feligres_id, fecha_movimiento, id),
    KEY ix_mov_sit_iglesia_fecha (iglesia_id, fecha_movimiento, situacion_nueva),
    CONSTRAINT fk_mov_sit_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT fk_mov_sit_iglesia FOREIGN KEY (iglesia_id) REFERENCES iglesia (id),
    CONSTRAINT fk_mov_sit_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_mov_sit_motivo FOREIGN KEY (motivo_codigo, situacion_nueva)
        REFERENCES motivo_situacion (codigo, situacion),
    CONSTRAINT ck_mov_sit_cambio CHECK (situacion_anterior <> situacion_nueva),
    CONSTRAINT ck_mov_sit_motivo CHECK (CHAR_LENGTH(TRIM(motivo)) > 0)
) ENGINE = InnoDB;

CREATE TABLE familiar_feligres (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    feligres_id BIGINT UNSIGNED NOT NULL,
    parentesco VARCHAR(60) NOT NULL,
    nombres_completos VARCHAR(200) NOT NULL,
    fecha_nacimiento DATE,
    lugar_nacimiento VARCHAR(160),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    KEY ix_familiar_feligres_vigentes (feligres_id, archivado_en, id),
    CONSTRAINT fk_familiar_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT ck_familiar_datos CHECK (
        CHAR_LENGTH(TRIM(parentesco)) > 0 AND CHAR_LENGTH(TRIM(nombres_completos)) > 0
    ),
    CONSTRAINT ck_familiar_feligres_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE estudio_feligres (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    feligres_id BIGINT UNSIGNED NOT NULL,
    institucion VARCHAR(180) NOT NULL,
    nivel_estudio VARCHAR(100) NOT NULL,
    profesion_especialidad VARCHAR(160),
    estado ENUM('EN_CURSO', 'CONCLUIDO', 'INCOMPLETO') NOT NULL,
    anio_inicio SMALLINT UNSIGNED,
    anio_fin SMALLINT UNSIGNED,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    KEY ix_estudio_feligres_vigentes (feligres_id, archivado_en, id),
    CONSTRAINT fk_estudio_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT ck_estudio_datos CHECK (
        CHAR_LENGTH(TRIM(institucion)) > 0 AND CHAR_LENGTH(TRIM(nivel_estudio)) > 0
    ),
    CONSTRAINT ck_estudio_periodo CHECK (
        (anio_inicio IS NULL OR anio_inicio BETWEEN 1000 AND 9999)
        AND (anio_fin IS NULL OR anio_fin BETWEEN 1000 AND 9999)
        AND (anio_inicio IS NULL OR anio_fin IS NULL OR anio_fin >= anio_inicio)
        AND (estado <> 'EN_CURSO' OR anio_fin IS NULL)
    ),
    CONSTRAINT ck_estudio_feligres_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE experiencia_laboral_feligres (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    feligres_id BIGINT UNSIGNED NOT NULL,
    institucion VARCHAR(180) NOT NULL,
    cargo_desempenado VARCHAR(140) NOT NULL,
    sector VARCHAR(80) NOT NULL,
    anio_inicio SMALLINT UNSIGNED NOT NULL,
    anio_fin SMALLINT UNSIGNED,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    KEY ix_experiencia_laboral_feligres_vigentes (feligres_id, archivado_en, id),
    CONSTRAINT fk_experiencia_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT ck_experiencia_datos CHECK (
        CHAR_LENGTH(TRIM(institucion)) > 0
        AND CHAR_LENGTH(TRIM(cargo_desempenado)) > 0
        AND CHAR_LENGTH(TRIM(sector)) > 0
    ),
    CONSTRAINT ck_experiencia_periodo CHECK (
        anio_inicio BETWEEN 1000 AND 9999
        AND (anio_fin IS NULL OR (anio_fin >= anio_inicio AND anio_fin <= 9999))
    ),
    CONSTRAINT ck_experiencia_laboral_feligres_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE capacitacion_feligres (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    feligres_id BIGINT UNSIGNED NOT NULL,
    nombre VARCHAR(180) NOT NULL,
    organizador VARCHAR(180) NOT NULL,
    fecha_capacitacion DATE NOT NULL,
    horas DECIMAL(7,2),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    KEY ix_capacitacion_feligres_vigentes (feligres_id, archivado_en, id),
    CONSTRAINT fk_capacitacion_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT ck_capacitacion_datos CHECK (
        CHAR_LENGTH(TRIM(nombre)) > 0 AND CHAR_LENGTH(TRIM(organizador)) > 0
    ),
    CONSTRAINT ck_capacitacion_horas CHECK (horas IS NULL OR horas > 0),
    CONSTRAINT ck_capacitacion_feligres_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- RQ-TRA / RQ-CTR | Solicitudes, participantes e historial de afiliación.
-- Crear la cabecera, los participantes y una reserva por participante dentro
-- de la misma transacción. Validar un integrante para individual y dos o más
-- para masivo. Las reservas garantizan origen, alta y unicidad por feligrés.
-- Para resolver, el backend comprueba la jurisdicción y el estado PENDIENTE,
-- bloquea iglesias, fichas y solicitud en un orden coherente, libera reservas
-- y registra el resultado dentro de la transacción. Si acepta, actualiza las
-- fichas, cierra las afiliaciones previas y abre las de destino. Si rechaza o
-- cancela, las fichas conservan su iglesia. Cabecera y detalle se conservan.

CREATE TABLE traslado (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    tipo ENUM('INDIVIDUAL', 'MASIVO') NOT NULL,
    iglesia_origen_id BIGINT UNSIGNED NOT NULL,
    iglesia_destino_id BIGINT UNSIGNED NOT NULL,
    motivo VARCHAR(500),
    estado ENUM('PENDIENTE', 'ACEPTADO', 'RECHAZADO', 'CANCELADO') NOT NULL DEFAULT 'PENDIENTE',
    iglesias_deben_estar_activas TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN estado = 'PENDIENTE' THEN 1 END
    ) STORED,
    solicitado_por BIGINT UNSIGNED NOT NULL,
    solicitado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resuelto_por BIGINT UNSIGNED,
    resuelto_en DATETIME(6),
    motivo_resolucion VARCHAR(500),
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_traslado_id_tipo (id, tipo),
    UNIQUE KEY uq_traslado_origen_estado_fk (id, iglesia_origen_id, estado),
    UNIQUE KEY uq_traslado_destino_estado_fk (id, iglesia_destino_id, estado),
    KEY ix_traslado_destino_estado (iglesia_destino_id, estado, solicitado_en),
    KEY ix_traslado_origen_estado (iglesia_origen_id, estado, solicitado_en),
    CONSTRAINT fk_traslado_origen FOREIGN KEY (iglesia_origen_id) REFERENCES iglesia (id),
    CONSTRAINT fk_traslado_destino FOREIGN KEY (iglesia_destino_id) REFERENCES iglesia (id),
    CONSTRAINT fk_traslado_origen_activa FOREIGN KEY (iglesia_origen_id, iglesias_deben_estar_activas)
        REFERENCES iglesia (id, activa),
    CONSTRAINT fk_traslado_destino_activa FOREIGN KEY (iglesia_destino_id, iglesias_deben_estar_activas)
        REFERENCES iglesia (id, activa),
    CONSTRAINT fk_traslado_solicitante FOREIGN KEY (solicitado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_traslado_responsable FOREIGN KEY (resuelto_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_traslado_iglesias CHECK (iglesia_origen_id <> iglesia_destino_id),
    CONSTRAINT ck_traslado_resolucion CHECK (
        (estado = 'PENDIENTE' AND resuelto_por IS NULL AND resuelto_en IS NULL AND motivo_resolucion IS NULL)
        OR (estado <> 'PENDIENTE' AND resuelto_por IS NOT NULL
            AND resuelto_en IS NOT NULL AND resuelto_en >= solicitado_en)
    ),
    CONSTRAINT ck_traslado_motivo_resolucion CHECK (
        estado NOT IN ('RECHAZADO', 'CANCELADO')
        OR (motivo_resolucion IS NOT NULL AND CHAR_LENGTH(TRIM(motivo_resolucion)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE traslado_feligres (
    traslado_id BIGINT UNSIGNED NOT NULL,
    feligres_id BIGINT UNSIGNED NOT NULL,
    tipo ENUM('INDIVIDUAL', 'MASIVO') NOT NULL,
    posicion INT UNSIGNED NOT NULL,
    PRIMARY KEY (traslado_id, feligres_id),
    UNIQUE KEY uq_traslado_posicion (traslado_id, posicion),
    KEY ix_traslado_feligres_historial (feligres_id, traslado_id),
    CONSTRAINT fk_traslado_detalle_tipo FOREIGN KEY (traslado_id, tipo) REFERENCES traslado (id, tipo),
    CONSTRAINT fk_traslado_detalle_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT ck_traslado_detalle_posicion CHECK (
        posicion > 0 AND (tipo <> 'INDIVIDUAL' OR posicion = 1)
    )
) ENGINE = InnoDB;

CREATE TABLE reserva_traslado_feligres (
    feligres_id BIGINT UNSIGNED NOT NULL,
    traslado_id BIGINT UNSIGNED NOT NULL,
    iglesia_origen_id BIGINT UNSIGNED NOT NULL,
    estado_traslado ENUM('PENDIENTE', 'ACEPTADO', 'RECHAZADO', 'CANCELADO')
        GENERATED ALWAYS AS ('PENDIENTE') STORED,
    situacion_feligres ENUM('ALTA', 'BAJA') GENERATED ALWAYS AS ('ALTA') STORED,
    PRIMARY KEY (feligres_id),
    CONSTRAINT fk_reserva_traslado_detalle FOREIGN KEY (traslado_id, feligres_id)
        REFERENCES traslado_feligres (traslado_id, feligres_id),
    CONSTRAINT fk_reserva_traslado_pendiente FOREIGN KEY (traslado_id, iglesia_origen_id, estado_traslado)
        REFERENCES traslado (id, iglesia_origen_id, estado),
    CONSTRAINT fk_reserva_traslado_feligres_alta FOREIGN KEY (feligres_id, iglesia_origen_id, situacion_feligres)
        REFERENCES feligres (id, iglesia_id, situacion)
) ENGINE = InnoDB;

-- Afiliación con fin exclusivo. La afiliación abierta identifica la iglesia
-- asignada aunque el feligrés esté en baja. Usar también los movimientos de
-- situación para reconstruir la membresía activa a una fecha de corte.
-- El backend registra la afiliación inicial al crear la ficha y conserva
-- los intervalos no superpuestos al cambiar la iglesia.

CREATE TABLE feligres_afiliacion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    feligres_id BIGINT UNSIGNED NOT NULL,
    iglesia_id BIGINT UNSIGNED NOT NULL,
    vigente_desde DATETIME(6) NOT NULL,
    vigente_hasta DATETIME(6),
    traslado_id BIGINT UNSIGNED,
    estado_traslado ENUM('PENDIENTE', 'ACEPTADO', 'RECHAZADO', 'CANCELADO')
        GENERATED ALWAYS AS ('ACEPTADO') STORED,
    motivo VARCHAR(500) NOT NULL,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrada_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    abierto TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN vigente_hasta IS NULL THEN 1 END
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_afiliacion_feligres_abierta (feligres_id, abierto),
    UNIQUE KEY uq_afiliacion_feligres_inicio (feligres_id, vigente_desde),
    UNIQUE KEY uq_afiliacion_traslado_feligres (traslado_id, feligres_id),
    KEY ix_afiliacion_iglesia_periodo (iglesia_id, vigente_desde, vigente_hasta),
    CONSTRAINT fk_afiliacion_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT fk_afiliacion_iglesia FOREIGN KEY (iglesia_id) REFERENCES iglesia (id),
    CONSTRAINT fk_afiliacion_detalle FOREIGN KEY (traslado_id, feligres_id)
        REFERENCES traslado_feligres (traslado_id, feligres_id),
    CONSTRAINT fk_afiliacion_traslado_aceptado FOREIGN KEY (traslado_id, iglesia_id, estado_traslado)
        REFERENCES traslado (id, iglesia_destino_id, estado),
    CONSTRAINT fk_afiliacion_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_afiliacion_intervalo CHECK (vigente_hasta IS NULL OR vigente_hasta > vigente_desde),
    CONSTRAINT ck_afiliacion_motivo CHECK (CHAR_LENGTH(TRIM(motivo)) > 0)
) ENGINE = InnoDB;

-- RQ-PAT | La asignación o resolución del bien y su movimiento histórico se
-- escriben juntos. Un bien transferido conserva su id y cambia de responsable.

CREATE TABLE bien_patrimonial (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    iglesia_id BIGINT UNSIGNED NOT NULL,
    codigo_inventario VARCHAR(60),
    nombre VARCHAR(160) NOT NULL,
    tipo_bien VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    tipo_tenencia ENUM('PROPIO', 'ALQUILADO', 'CEDIDO', 'OTRO') NOT NULL,
    material_construccion VARCHAR(100),
    conservacion ENUM('BUENO', 'REGULAR', 'MALO'),
    direccion VARCHAR(255),
    descripcion TEXT,
    fecha_alta DATE NOT NULL,
    fecha_resolucion DATE,
    requiere_iglesia_activa TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN fecha_resolucion IS NULL THEN 1 END
    ) STORED,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_bien_codigo_inventario (codigo_inventario),
    KEY ix_bien_iglesia_resolucion (iglesia_id, fecha_resolucion),
    CONSTRAINT fk_bien_iglesia FOREIGN KEY (iglesia_id) REFERENCES iglesia (id),
    CONSTRAINT fk_bien_iglesia_activa FOREIGN KEY (iglesia_id, requiere_iglesia_activa)
        REFERENCES iglesia (id, activa),
    CONSTRAINT fk_bien_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_bien_tipo FOREIGN KEY (tipo_bien) REFERENCES tipo_bien_patrimonial (codigo),
    CONSTRAINT ck_bien_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_bien_resolucion CHECK (fecha_resolucion IS NULL OR fecha_resolucion >= fecha_alta)
) ENGINE = InnoDB;

CREATE TABLE movimiento_patrimonial (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    bien_id BIGINT UNSIGNED NOT NULL,
    tipo ENUM('TRANSFERENCIA', 'LIQUIDACION', 'DEVOLUCION', 'BAJA') NOT NULL,
    iglesia_origen_id BIGINT UNSIGNED NOT NULL,
    iglesia_destino_id BIGINT UNSIGNED,
    fecha_movimiento DATE NOT NULL,
    motivo VARCHAR(500) NOT NULL,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_mov_patrimonio_historial (bien_id, fecha_movimiento, id),
    CONSTRAINT fk_mov_patrimonio_bien FOREIGN KEY (bien_id) REFERENCES bien_patrimonial (id),
    CONSTRAINT fk_mov_patrimonio_origen FOREIGN KEY (iglesia_origen_id) REFERENCES iglesia (id),
    CONSTRAINT fk_mov_patrimonio_destino FOREIGN KEY (iglesia_destino_id) REFERENCES iglesia (id),
    CONSTRAINT fk_mov_patrimonio_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_mov_patrimonio_destino CHECK (
        (tipo = 'TRANSFERENCIA' AND iglesia_destino_id IS NOT NULL
            AND iglesia_origen_id <> iglesia_destino_id)
        OR (tipo <> 'TRANSFERENCIA' AND iglesia_destino_id IS NULL)
    ),
    CONSTRAINT ck_mov_patrimonio_motivo CHECK (CHAR_LENGTH(TRIM(motivo)) > 0)
) ENGINE = InnoDB;

-- RQ-DIE | Aportes y constancias administrativas con folio y versiones.
-- El backend valida la escala de la moneda. Los subtotales se agrupan
-- por moneda. La clave de operación protege los reintentos de registro.
-- Una anulación conserva el importe original, el motivo y el responsable.

CREATE TABLE aporte (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    feligres_id BIGINT UNSIGNED NOT NULL,
    iglesia_receptora_id BIGINT UNSIGNED NOT NULL,
    concepto VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    metodo_codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci,
    clave_operacion BINARY(16),
    monto DECIMAL(19,4) NOT NULL,
    moneda CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'PEN',
    fecha_aporte DATE NOT NULL,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    anulado_en DATETIME(6),
    anulado_por BIGINT UNSIGNED,
    motivo_anulacion VARCHAR(500),
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_aporte_operacion (iglesia_receptora_id, clave_operacion),
    KEY ix_aporte_feligres_fecha (feligres_id, fecha_aporte),
    KEY ix_aporte_iglesia_fecha (iglesia_receptora_id, fecha_aporte, concepto),
    CONSTRAINT fk_aporte_feligres FOREIGN KEY (feligres_id) REFERENCES feligres (id),
    CONSTRAINT fk_aporte_iglesia FOREIGN KEY (iglesia_receptora_id) REFERENCES iglesia (id),
    CONSTRAINT fk_aporte_registrado_por FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_aporte_concepto FOREIGN KEY (concepto) REFERENCES concepto_aporte (codigo),
    CONSTRAINT fk_aporte_metodo FOREIGN KEY (metodo_codigo) REFERENCES metodo_aporte (codigo),
    CONSTRAINT fk_aporte_moneda FOREIGN KEY (moneda) REFERENCES moneda (codigo_iso3),
    CONSTRAINT fk_aporte_anulado_por FOREIGN KEY (anulado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_aporte_monto CHECK (monto > 0),
    CONSTRAINT ck_aporte_anulacion CHECK (
        (anulado_en IS NULL AND anulado_por IS NULL AND motivo_anulacion IS NULL)
        OR (anulado_en IS NOT NULL AND anulado_en >= registrado_en AND anulado_por IS NOT NULL
            AND motivo_anulacion IS NOT NULL AND CHAR_LENGTH(TRIM(motivo_anulacion)) > 0)
    )
) ENGINE = InnoDB;

-- RQ-MIS / RQ-REP-01 / RQ-REP-06 | El informe prueba el registro mensual y el
-- prototipo permite entrada trimestral. Un trimestre puede declararse como
-- total directo o sumarse desde sus meses. El servidor registra uno o tres
-- meses reservados en la misma transacción al crear o restaurar la actividad.
-- Antes de archivarla, libera las reservas en esa misma transacción.
-- Los consolidados trimestral y semestral se calculan a partir de estos datos.

CREATE TABLE actividad_misionera (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    iglesia_id BIGINT UNSIGNED NOT NULL,
    periodo_tipo ENUM('MENSUAL', 'TRIMESTRAL') NOT NULL DEFAULT 'MENSUAL',
    periodo_inicio DATE NOT NULL,
    personas_visitadas INT UNSIGNED NOT NULL DEFAULT 0,
    enfermos_visitados INT UNSIGNED NOT NULL DEFAULT 0,
    nuevos_contactos INT UNSIGNED NOT NULL DEFAULT 0,
    estudios_biblicos INT UNSIGNED NOT NULL DEFAULT 0,
    bautizos_reportados INT UNSIGNED NOT NULL DEFAULT 0,
    informe TEXT,
    plan_seguimiento TEXT,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actualizado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    registro_vigente TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN archivado_en IS NULL THEN 1 END
    ) STORED,
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_actividad_iglesia_periodo (iglesia_id, periodo_inicio, registro_vigente),
    UNIQUE KEY uq_actividad_mes_fk (id, iglesia_id, periodo_tipo, periodo_inicio, registro_vigente),
    KEY ix_actividad_periodo_iglesia (periodo_inicio, iglesia_id),
    CONSTRAINT fk_actividad_iglesia FOREIGN KEY (iglesia_id) REFERENCES iglesia (id),
    CONSTRAINT fk_actividad_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_actividad_periodo CHECK (
        DAYOFMONTH(periodo_inicio) = 1
        AND (periodo_tipo = 'MENSUAL' OR MONTH(periodo_inicio) IN (1, 4, 7, 10))
    ),
    CONSTRAINT ck_actividad_misionera_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Conservar una clave por iglesia y mes cubierto por un reporte vigente.

CREATE TABLE reserva_mes_actividad (
    iglesia_id BIGINT UNSIGNED NOT NULL,
    mes DATE NOT NULL,
    actividad_id BIGINT UNSIGNED NOT NULL,
    periodo_tipo ENUM('MENSUAL', 'TRIMESTRAL') NOT NULL,
    periodo_inicio DATE NOT NULL,
    actividad_vigente TINYINT UNSIGNED GENERATED ALWAYS AS (1) STORED,
    PRIMARY KEY (iglesia_id, mes),
    CONSTRAINT fk_reserva_actividad FOREIGN KEY (
        actividad_id, iglesia_id, periodo_tipo, periodo_inicio, actividad_vigente
    ) REFERENCES actividad_misionera (
        id, iglesia_id, periodo_tipo, periodo_inicio, registro_vigente
    ),
    CONSTRAINT ck_reserva_periodo_mes CHECK (
        DAYOFMONTH(mes) = 1 AND mes >= periodo_inicio
        AND (
            (periodo_tipo = 'MENSUAL' AND mes = periodo_inicio)
            OR (periodo_tipo = 'TRIMESTRAL' AND TIMESTAMPDIFF(MONTH, periodo_inicio, mes) <= 2)
        )
    )
) ENGINE = InnoDB;

-- Indicadores adicionales administrables. El código y la unidad de medida
-- de un indicador utilizado se conservan para que su historia sea comparable.

CREATE TABLE indicador_misionero (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    unidad_medida VARCHAR(65) NOT NULL,
    agregacion ENUM('SUMA', 'ULTIMO', 'SIN_AGREGACION') NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    CONSTRAINT ck_indicador_misionero_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_indicador_misionero_datos CHECK (
        CHAR_LENGTH(TRIM(nombre)) > 0 AND CHAR_LENGTH(TRIM(unidad_medida)) > 0
    ),
    CONSTRAINT ck_indicador_misionero_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE actividad_misionera_indicador (
    actividad_id BIGINT UNSIGNED NOT NULL,
    indicador_codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    valor DECIMAL(19,4) NOT NULL,
    PRIMARY KEY (actividad_id, indicador_codigo),
    CONSTRAINT fk_actividad_indicador_actividad FOREIGN KEY (actividad_id) REFERENCES actividad_misionera (id),
    CONSTRAINT fk_actividad_indicador_catalogo FOREIGN KEY (indicador_codigo) REFERENCES indicador_misionero (codigo),
    CONSTRAINT ck_actividad_indicador_valor CHECK (valor >= 0)
) ENGINE = InnoDB;

-- RQ-ELE / RQ-REP-05 | Una elección agrupa los cargos de una directiva.
-- El nivel del cargo debe coincidir con el de la unidad elegida. La FK exige
-- bautismo. El servidor comprueba su fecha, el Alta y la pertenencia a la
-- jurisdicción al efectuar la elección y controla la vigencia de cada cargo.
-- Al asignar o reemplazar un oficial, bloquear la unidad y verificar que
-- las fechas caigan dentro del periodo y el mismo cargo no se superponga.
-- fecha_cese identifica el primer día en que el oficial ya no está vigente.
-- Para autorizar la asignación, el servidor bloquea también al feligrés para
-- coordinar la verificación de Alta con las bajas y traslados simultáneos.

CREATE TABLE eleccion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    unidad_id BIGINT UNSIGNED NOT NULL,
    nivel TINYINT UNSIGNED NOT NULL,
    fecha_eleccion DATE NOT NULL,
    fecha_desde DATE NOT NULL,
    fecha_hasta DATE NOT NULL,
    observaciones TEXT,
    registrada_por BIGINT UNSIGNED NOT NULL,
    registrada_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    registro_vigente TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN archivado_en IS NULL THEN 1 END
    ) STORED,
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_eleccion_id_nivel (id, nivel),
    UNIQUE KEY uq_eleccion_unidad_periodo (unidad_id, fecha_desde, fecha_hasta, registro_vigente),
    KEY ix_eleccion_nivel_periodo (nivel, fecha_desde, fecha_hasta),
    CONSTRAINT fk_eleccion_unidad FOREIGN KEY (unidad_id, nivel) REFERENCES unidad_organizativa (id, nivel),
    CONSTRAINT fk_eleccion_usuario FOREIGN KEY (registrada_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_eleccion_nivel CHECK (nivel BETWEEN 3 AND 5),
    CONSTRAINT ck_eleccion_periodo CHECK (fecha_hasta >= fecha_desde AND fecha_eleccion <= fecha_hasta),
    CONSTRAINT ck_eleccion_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE oficial_elegido (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    eleccion_id BIGINT UNSIGNED NOT NULL,
    nivel TINYINT UNSIGNED NOT NULL,
    cargo_id BIGINT UNSIGNED NOT NULL,
    feligres_id BIGINT UNSIGNED NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_cese DATE,
    motivo_cese VARCHAR(500),
    cese_por BIGINT UNSIGNED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_oficial_cargo_inicio (eleccion_id, cargo_id, fecha_inicio),
    KEY ix_oficial_feligres_fecha (feligres_id, fecha_inicio),
    CONSTRAINT fk_oficial_eleccion FOREIGN KEY (eleccion_id, nivel) REFERENCES eleccion (id, nivel),
    CONSTRAINT fk_oficial_cargo FOREIGN KEY (cargo_id, nivel) REFERENCES cargo (id, nivel),
    CONSTRAINT fk_oficial_feligres_bautizado FOREIGN KEY (feligres_id) REFERENCES bautismo (feligres_id),
    CONSTRAINT fk_oficial_cese_por FOREIGN KEY (cese_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_oficial_cese CHECK (
        (fecha_cese IS NULL AND motivo_cese IS NULL AND cese_por IS NULL)
        OR (fecha_cese IS NOT NULL AND fecha_cese >= fecha_inicio AND cese_por IS NOT NULL
            AND motivo_cese IS NOT NULL AND CHAR_LENGTH(TRIM(motivo_cese)) > 0)
    )
) ENGINE = InnoDB;

-- Gestión documental. clave_objeto identifica contenido privado en el servicio
-- de almacenamiento. Autorizar la descarga según la entidad y la jurisdicción.

CREATE TABLE archivo (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    unidad_id BIGINT UNSIGNED NOT NULL,
    clave_objeto VARCHAR(500) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nombre_original VARCHAR(255) NOT NULL,
    tipo_mime VARCHAR(127) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    bytes BIGINT UNSIGNED NOT NULL,
    sha256 BINARY(32) NOT NULL,
    registrado_por BIGINT UNSIGNED NOT NULL,
    registrado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uq_archivo_objeto (clave_objeto),
    UNIQUE KEY uq_archivo_id_unidad (id, unidad_id),
    KEY ix_archivo_unidad_fecha (unidad_id, registrado_en),
    CONSTRAINT fk_archivo_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_archivo_usuario FOREIGN KEY (registrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_archivo_meta CHECK (
        CHAR_LENGTH(TRIM(clave_objeto)) > 0 AND CHAR_LENGTH(TRIM(nombre_original)) > 0
        AND CHAR_LENGTH(TRIM(tipo_mime)) > 0 AND bytes > 0
    ),
    CONSTRAINT ck_archivo_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

-- Emisiones versionadas para los flujos originales de constancia de aporte,
-- certificado de bautismo, carta de traslado y acta de elección.
-- El servidor comprueba la vigencia y jurisdicción del registro de origen,
-- construye el folio, genera el archivo privado y conserva las versiones.
-- Al sustituir un documento, anular la versión vigente y emitir la nueva
-- dentro de la misma transacción. Una anulación del aporte o de la elección
-- debe anular la constancia o el acta vigente cuando corresponda.

CREATE TABLE documento_emitido (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    tipo ENUM('CONSTANCIA_APORTE', 'CERTIFICADO_BAUTISMO', 'CARTA_TRASLADO', 'ACTA_ELECCION') NOT NULL,
    folio VARCHAR(80) NOT NULL,
    numero_version SMALLINT UNSIGNED NOT NULL DEFAULT 1,
    unidad_emisora_id BIGINT UNSIGNED NOT NULL,
    aporte_id BIGINT UNSIGNED,
    bautismo_feligres_id BIGINT UNSIGNED,
    traslado_id BIGINT UNSIGNED,
    eleccion_id BIGINT UNSIGNED,
    registro_origen_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        COALESCE(aporte_id, bautismo_feligres_id, traslado_id, eleccion_id)
    ) STORED,
    archivo_id BIGINT UNSIGNED NOT NULL,
    emitido_por BIGINT UNSIGNED NOT NULL,
    emitido_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    anulado_en DATETIME(6),
    anulado_por BIGINT UNSIGNED,
    motivo_anulacion VARCHAR(500),
    vigente TINYINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN anulado_en IS NULL THEN 1 END
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_documento_emisor_folio (unidad_emisora_id, tipo, folio),
    UNIQUE KEY uq_documento_origen_version (tipo, registro_origen_id, numero_version),
    UNIQUE KEY uq_documento_origen_vigente (tipo, registro_origen_id, vigente),
    KEY ix_documento_emisor_fecha (unidad_emisora_id, emitido_en),
    CONSTRAINT fk_emitido_unidad FOREIGN KEY (unidad_emisora_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_emitido_aporte FOREIGN KEY (aporte_id) REFERENCES aporte (id),
    CONSTRAINT fk_emitido_bautismo FOREIGN KEY (bautismo_feligres_id) REFERENCES bautismo (feligres_id),
    CONSTRAINT fk_emitido_traslado FOREIGN KEY (traslado_id) REFERENCES traslado (id),
    CONSTRAINT fk_emitido_eleccion FOREIGN KEY (eleccion_id) REFERENCES eleccion (id),
    CONSTRAINT fk_emitido_archivo FOREIGN KEY (archivo_id, unidad_emisora_id) REFERENCES archivo (id, unidad_id),
    CONSTRAINT fk_emitido_usuario FOREIGN KEY (emitido_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_emitido_anulador FOREIGN KEY (anulado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_documento_emitido_folio CHECK (CHAR_LENGTH(TRIM(folio)) > 0 AND numero_version > 0),
    CONSTRAINT ck_documento_emitido_origen CHECK (
        (tipo = 'CONSTANCIA_APORTE' AND aporte_id IS NOT NULL AND bautismo_feligres_id IS NULL
            AND traslado_id IS NULL AND eleccion_id IS NULL)
        OR (tipo = 'CERTIFICADO_BAUTISMO' AND aporte_id IS NULL AND bautismo_feligres_id IS NOT NULL
            AND traslado_id IS NULL AND eleccion_id IS NULL)
        OR (tipo = 'CARTA_TRASLADO' AND aporte_id IS NULL AND bautismo_feligres_id IS NULL
            AND traslado_id IS NOT NULL AND eleccion_id IS NULL)
        OR (tipo = 'ACTA_ELECCION' AND aporte_id IS NULL AND bautismo_feligres_id IS NULL
            AND traslado_id IS NULL AND eleccion_id IS NOT NULL)
    ),
    CONSTRAINT ck_documento_emitido_anulacion CHECK (
        (anulado_en IS NULL AND anulado_por IS NULL AND motivo_anulacion IS NULL)
        OR (anulado_en IS NOT NULL AND anulado_en >= emitido_en AND anulado_por IS NOT NULL
            AND motivo_anulacion IS NOT NULL AND CHAR_LENGTH(TRIM(motivo_anulacion)) > 0)
    )
) ENGINE = InnoDB;

-- RQ-IMP | Área de validación para la vista previa de Excel. La confirmación
-- bloquea el lote, verifica que todas sus filas sean válidas, vuelve a comprobar
-- los documentos y referencias y escribe el lote completo en una transacción.
-- datos puede limpiarse al finalizar o cancelar para evitar duplicar información
-- personal. El número de fila identifica la posición en la hoja de la plantilla.

-- La definición de columnas y encabezados puede evolucionar. Cada lote
-- conserva la versión con la que se interpretó. El código de importación
-- identifica un flujo implementado en el servidor.

CREATE TABLE plantilla_importacion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uq_plantilla_codigo (codigo),
    CONSTRAINT ck_plantilla_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_plantilla_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_plantilla_importacion_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE plantilla_importacion_version (
    plantilla_id BIGINT UNSIGNED NOT NULL,
    numero_version SMALLINT UNSIGNED NOT NULL,
    esquema_columnas JSON NOT NULL,
    registrada_por BIGINT UNSIGNED NOT NULL,
    registrada_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (plantilla_id, numero_version),
    CONSTRAINT fk_plantilla_version_plantilla FOREIGN KEY (plantilla_id) REFERENCES plantilla_importacion (id),
    CONSTRAINT fk_plantilla_version_usuario FOREIGN KEY (registrada_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT ck_plantilla_version_numero CHECK (numero_version > 0),
    CONSTRAINT ck_plantilla_version_columnas CHECK (
        JSON_TYPE(esquema_columnas) = 'ARRAY' AND JSON_LENGTH(esquema_columnas) > 0
    )
) ENGINE = InnoDB;

CREATE TABLE lote_importacion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    plantilla_id BIGINT UNSIGNED NOT NULL,
    version_plantilla SMALLINT UNSIGNED NOT NULL,
    archivo_id BIGINT UNSIGNED NOT NULL,
    unidad_id BIGINT UNSIGNED NOT NULL,
    estado ENUM('CARGADO', 'OBSERVADO', 'VALIDADO', 'IMPORTADO', 'CANCELADO') NOT NULL DEFAULT 'CARGADO',
    cargado_por BIGINT UNSIGNED NOT NULL,
    cargado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    validado_en DATETIME(6),
    cerrado_por BIGINT UNSIGNED,
    cerrado_en DATETIME(6),
    version_fila BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY ix_importacion_unidad_fecha (unidad_id, cargado_en),
    CONSTRAINT fk_importacion_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_importacion_usuario_carga FOREIGN KEY (cargado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_importacion_usuario_cierre FOREIGN KEY (cerrado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_importacion_archivo FOREIGN KEY (archivo_id, unidad_id) REFERENCES archivo (id, unidad_id),
    CONSTRAINT fk_importacion_plantilla_version FOREIGN KEY (plantilla_id, version_plantilla)
        REFERENCES plantilla_importacion_version (plantilla_id, numero_version),
    CONSTRAINT ck_importacion_validacion CHECK (
        (estado = 'CARGADO' AND validado_en IS NULL)
        OR (estado IN ('OBSERVADO', 'VALIDADO', 'IMPORTADO')
            AND validado_en IS NOT NULL AND validado_en >= cargado_en)
        OR (estado = 'CANCELADO' AND (validado_en IS NULL OR validado_en >= cargado_en))
    ),
    CONSTRAINT ck_importacion_cierre CHECK (
        (estado IN ('CARGADO', 'OBSERVADO', 'VALIDADO') AND cerrado_por IS NULL AND cerrado_en IS NULL)
        OR (estado IN ('IMPORTADO', 'CANCELADO') AND cerrado_por IS NOT NULL AND cerrado_en IS NOT NULL
            AND cerrado_en >= cargado_en AND (validado_en IS NULL OR cerrado_en >= validado_en))
    )
) ENGINE = InnoDB;

CREATE TABLE fila_importacion (
    lote_id BIGINT UNSIGNED NOT NULL,
    numero_fila INT UNSIGNED NOT NULL,
    datos JSON,
    PRIMARY KEY (lote_id, numero_fila),
    CONSTRAINT fk_fila_importacion_lote FOREIGN KEY (lote_id) REFERENCES lote_importacion (id),
    CONSTRAINT ck_importacion_fila_numero CHECK (numero_fila > 0),
    CONSTRAINT ck_importacion_fila_datos CHECK (datos IS NULL OR JSON_TYPE(datos) = 'OBJECT')
) ENGINE = InnoDB;

-- Diagnóstico por fila. Guardar mensajes sin copiar valores personales innecesarios.
-- Al confirmar, el servidor compara version_fila con la versión de la vista previa.

CREATE TABLE incidencia_importacion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    lote_id BIGINT UNSIGNED NOT NULL,
    numero_fila INT UNSIGNED NOT NULL,
    columna VARCHAR(120),
    severidad ENUM('ERROR', 'ADVERTENCIA') NOT NULL,
    codigo VARCHAR(50) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    mensaje VARCHAR(500) NOT NULL,
    PRIMARY KEY (id),
    KEY ix_incidencia_importacion_lote (lote_id, severidad, numero_fila),
    CONSTRAINT fk_incidencia_fila FOREIGN KEY (lote_id, numero_fila)
        REFERENCES fila_importacion (lote_id, numero_fila),
    CONSTRAINT ck_incidencia_datos CHECK (
        REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c') AND CHAR_LENGTH(TRIM(mensaje)) > 0
    )
) ENGINE = InnoDB;

-- RQ-REP | Exportaciones de reportes con seguimiento y vencimiento.
-- Los códigos seleccionan reportes implementados. filtros guarda valores
-- validados por el servidor. La tarea hereda el alcance de quien la solicita,
-- que debe comprobarse al ejecutar y al descargar.

CREATE TABLE definicion_reporte (
    codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    descripcion VARCHAR(255),
    archivado_en DATETIME(6),
    archivado_por BIGINT UNSIGNED,
    motivo_archivo VARCHAR(500),
    PRIMARY KEY (codigo),
    CONSTRAINT ck_def_reporte_codigo CHECK (REGEXP_LIKE(codigo, '^[A-Z][A-Z0-9_]*$', 'c')),
    CONSTRAINT ck_def_reporte_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_definicion_reporte_archivo CHECK (
        (archivado_en IS NULL AND archivado_por IS NULL AND motivo_archivo IS NULL)
        OR (archivado_en IS NOT NULL AND archivado_por IS NOT NULL AND motivo_archivo IS NOT NULL
            AND CHAR_LENGTH(TRIM(motivo_archivo)) > 0)
    )
) ENGINE = InnoDB;

CREATE TABLE exportacion_reporte (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    reporte_codigo VARCHAR(40) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    unidad_id BIGINT UNSIGNED NOT NULL,
    solicitado_por BIGINT UNSIGNED NOT NULL,
    creado_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    iniciado_en DATETIME(6),
    concluido_en DATETIME(6),
    formato ENUM('PDF', 'XLSX') NOT NULL,
    filtros JSON NOT NULL,
    estado ENUM('PENDIENTE', 'PROCESANDO', 'COMPLETADO', 'FALLIDO', 'CANCELADO') NOT NULL DEFAULT 'PENDIENTE',
    archivo_id BIGINT UNSIGNED,
    vence_en DATETIME(6),
    codigo_error VARCHAR(60) CHARACTER SET ascii COLLATE ascii_general_ci,
    PRIMARY KEY (id),
    KEY ix_exportacion_cola (estado, creado_en, id),
    KEY ix_exportacion_expiracion (estado, vence_en),
    KEY ix_exportacion_solicitante (solicitado_por, creado_en),
    KEY ix_exportacion_unidad (unidad_id, creado_en),
    CONSTRAINT fk_exportacion_reporte FOREIGN KEY (reporte_codigo) REFERENCES definicion_reporte (codigo),
    CONSTRAINT fk_exportacion_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT fk_exportacion_usuario FOREIGN KEY (solicitado_por) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_exportacion_archivo FOREIGN KEY (archivo_id, unidad_id) REFERENCES archivo (id, unidad_id),
    CONSTRAINT ck_exportacion_filtros CHECK (JSON_TYPE(filtros) = 'OBJECT'),
    CONSTRAINT ck_exportacion_fechas CHECK (
        (iniciado_en IS NULL OR iniciado_en >= creado_en)
        AND (concluido_en IS NULL OR (concluido_en >= creado_en
            AND (iniciado_en IS NULL OR concluido_en >= iniciado_en)))
        AND (vence_en IS NULL OR (concluido_en IS NOT NULL AND vence_en > concluido_en))
    ),
    CONSTRAINT ck_exportacion_estado CHECK (
        (estado = 'PENDIENTE' AND iniciado_en IS NULL AND concluido_en IS NULL)
        OR (estado = 'PROCESANDO' AND iniciado_en IS NOT NULL AND concluido_en IS NULL)
        OR (estado IN ('COMPLETADO', 'FALLIDO') AND iniciado_en IS NOT NULL AND concluido_en IS NOT NULL)
        OR (estado = 'CANCELADO' AND concluido_en IS NOT NULL)
    ),
    CONSTRAINT ck_exportacion_resultado CHECK (
        (estado = 'COMPLETADO' AND archivo_id IS NOT NULL AND vence_en IS NOT NULL)
        OR (estado <> 'COMPLETADO' AND archivo_id IS NULL AND vence_en IS NULL)
    ),
    CONSTRAINT ck_exportacion_error CHECK (
        (estado = 'FALLIDO' AND codigo_error IS NOT NULL AND CHAR_LENGTH(TRIM(codigo_error)) > 0)
        OR (estado <> 'FALLIDO' AND codigo_error IS NULL)
    )
) ENGINE = InnoDB;

-- Bitácora de cambios y accesos de administración. La referencia al registro
-- permite claves simples o compuestas. La entidad y el tipo de evento provienen
-- de códigos de la aplicación. El correlativo enlaza eventos de una transacción
-- o solicitud. Los detalles deben excluir credenciales y datos personales que
-- no sean necesarios. Los procesos automáticos pueden tener actor nulo.

CREATE TABLE auditoria_evento (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ocurrido_en DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actor_id BIGINT UNSIGNED,
    unidad_id BIGINT UNSIGNED,
    evento VARCHAR(50) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    entidad VARCHAR(60) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
    registro_clave VARCHAR(180) COLLATE utf8mb4_0900_bin NOT NULL,
    correlacion BINARY(16),
    detalle JSON,
    PRIMARY KEY (id),
    KEY ix_auditoria_fecha (ocurrido_en, id),
    KEY ix_auditoria_actor_fecha (actor_id, ocurrido_en, id),
    KEY ix_auditoria_unidad_fecha (unidad_id, ocurrido_en, id),
    KEY ix_auditoria_registro (entidad, registro_clave, ocurrido_en, id),
    KEY ix_auditoria_correlacion (correlacion),
    CONSTRAINT fk_auditoria_usuario FOREIGN KEY (actor_id) REFERENCES usuario_administrativo (id),
    CONSTRAINT fk_auditoria_unidad FOREIGN KEY (unidad_id) REFERENCES unidad_organizativa (id),
    CONSTRAINT ck_auditoria_datos CHECK (
        REGEXP_LIKE(evento, '^[A-Z][A-Z0-9_]*$', 'c')
        AND REGEXP_LIKE(entidad, '^[A-Z][A-Z0-9_]*$', 'c') AND CHAR_LENGTH(TRIM(registro_clave)) > 0
    ),
    CONSTRAINT ck_auditoria_detalle CHECK (detalle IS NULL OR JSON_TYPE(detalle) = 'OBJECT')
) ENGINE = InnoDB;

-- Responsables de archivado en los registros mutables.

ALTER TABLE pais
    ADD CONSTRAINT fk_pais_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE idioma
    ADD CONSTRAINT fk_idioma_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE unidad_organizativa
    ADD CONSTRAINT fk_unidad_organizativa_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE unidad_traduccion
    ADD CONSTRAINT fk_unidad_traduccion_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE perfil
    ADD CONSTRAINT fk_perfil_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE modulo
    ADD CONSTRAINT fk_modulo_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE accion_permiso
    ADD CONSTRAINT fk_accion_permiso_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE perfil_permiso
    ADD CONSTRAINT fk_perfil_permiso_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE usuario_administrativo
    ADD CONSTRAINT fk_usuario_administrativo_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE cargo
    ADD CONSTRAINT fk_cargo_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE institucion
    ADD CONSTRAINT fk_institucion_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE ministro
    ADD CONSTRAINT fk_ministro_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE vigencia_ministro
    ADD CONSTRAINT fk_vigencia_ministro_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE familiar_feligres
    ADD CONSTRAINT fk_familiar_feligres_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE estudio_feligres
    ADD CONSTRAINT fk_estudio_feligres_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE experiencia_laboral_feligres
    ADD CONSTRAINT fk_experiencia_laboral_feligres_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE capacitacion_feligres
    ADD CONSTRAINT fk_capacitacion_feligres_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE actividad_misionera
    ADD CONSTRAINT fk_actividad_misionera_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE eleccion
    ADD CONSTRAINT fk_eleccion_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE tipo_identificacion
    ADD CONSTRAINT fk_tipo_identificacion_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE tipo_institucion
    ADD CONSTRAINT fk_tipo_institucion_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE tipo_bien_patrimonial
    ADD CONSTRAINT fk_tipo_bien_patrimonial_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE moneda
    ADD CONSTRAINT fk_moneda_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE concepto_aporte
    ADD CONSTRAINT fk_concepto_aporte_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE metodo_aporte
    ADD CONSTRAINT fk_metodo_aporte_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE motivo_situacion
    ADD CONSTRAINT fk_motivo_situacion_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE indicador_misionero
    ADD CONSTRAINT fk_indicador_misionero_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE plantilla_importacion
    ADD CONSTRAINT fk_plantilla_importacion_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE archivo
    ADD CONSTRAINT fk_archivo_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);

ALTER TABLE definicion_reporte
    ADD CONSTRAINT fk_definicion_reporte_archivo_usuario
        FOREIGN KEY (archivado_por) REFERENCES usuario_administrativo (id);
