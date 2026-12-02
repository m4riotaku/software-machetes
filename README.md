# Backend IMSSDARM

API REST para el sistema de gestión eclesiástica. Usa Java 21, Spring Boot 3.5, Maven, Lombok, MySQL 8.4 y Flyway. La arquitectura sigue el flujo **controller → service → repository → MySQL**. Los servicios delimitan las transacciones y aplican la jurisdicción. Los repositorios usan Spring JDBC y consultas parametrizadas sobre el DDL ampliado de 54 tablas.

## Levantar con Docker Compose

1. Copia `.env.example` a `.env`. Define `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD` e `IMSSDARM_BOOTSTRAP_PASSWORD`. La contraseña inicial debe tener entre 12 y 128 caracteres.
2. Ejecuta `docker compose up --build -d`.
3. Abre `http://localhost:8080/api/salud`. Debe devolver `{"estado":"ok"}`.
4. Inicia sesión con `IMSSDARM_BOOTSTRAP_USER`. A través de la API completa el árbol país → unión → asociación/distrito misionero → iglesia. Los catálogos tienen valores iniciales y la base empieza sin feligreses de ejemplo.

Docker conserva MySQL en `mysql-data` y los archivos privados del servidor en `server-data`. El usuario inicial se crea solo sobre una base sin cuentas. Después del primer arranque puedes retirar las dos variables de inicialización de `.env` y reiniciar la API.

## Ejecutar con Maven y un MySQL existente

Crea una base vacía con contraseña para el usuario de la API y permisos de inicialización de Flyway. Después ejecuta en Bash:

```bash
export DB_URL='jdbc:mysql://localhost:3306/imssdarm?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
export DB_USER=imssdarm
read -rs -p 'Contraseña de MySQL: ' DB_PASSWORD; export DB_PASSWORD; printf '\n'
export IMSSDARM_BOOTSTRAP_USER=administrador
read -rs -p 'Contraseña inicial de la aplicación: ' IMSSDARM_BOOTSTRAP_PASSWORD
export IMSSDARM_BOOTSTRAP_PASSWORD
export COOKIE_SECURE=false
export CORS_ORIGINS=http://localhost:5500
mvn clean package
java -jar target/imssdarm-backend-1.0.0.jar
```

Flyway ejecuta V1 (el DDL ampliado) y V2 (catálogos iniciales). Si ya aplicaste **el script ampliado de 54 tablas**, establece `IMSSDARM_BASELINE=true` solo para el primer arranque de esa base y luego retira la variable. El esquema original de 30 tablas requiere una migración de datos antes de aplicar esta versión.

## Conexión desde el frontend

El proyecto incluye `frontend/api-client.js`. Importa `crearApi` desde el JavaScript de tu sitio y sustituye las simulaciones de formularios del prototipo por llamadas a la API. Para desarrollo, sirve el frontend sobre HTTP y utiliza el mismo nombre de host en ambos servicios. `CORS_ORIGINS` admite una lista de orígenes exactos separados por comas.

```js
import { crearApi } from "./api-client.js";

const api = crearApi("http://localhost:8080");
const perfil = await api.iniciarSesion(usuario, clave);
const feligreses = await api.solicitar("/api/feligreses?limite=50");
const ficha = await api.solicitar(`/api/feligreses/${feligreses[0].id}`);
await api.solicitar(`/api/feligreses/${ficha.id}`, {
  method: "PATCH",
  data: { telefono: "999999999", version_fila: ficha.version_fila },
});
```

- **Flujo de sesión.** `GET /api/auth/csrf` devuelve el token CSRF. `POST /api/auth/login` recibe `username` y `password` como `application/x-www-form-urlencoded` y devuelve 204 con cookie `IMSSDARM_SESSION`. Lee un token CSRF nuevo después del login y envíalo en `X-CSRF-TOKEN` para las escrituras. Usa `credentials: "include"`. El cliente JS ya realiza estos pasos.
- **Errores.** La API devuelve `{"codigo":"…","mensaje":"…"}` para reglas de negocio, autenticación y errores de datos. Usa 400 para parámetros inválidos, 401 para sesión requerida, 403 para acceso denegado, 404 para registros inaccesibles o ausentes, 409 para conflictos y 422 para restricciones de datos.
- **Convenciones.** Los cuerpos JSON usan nombres `snake_case`. Las fechas son `YYYY-MM-DD` y los instantes de negocio se registran en UTC. Las listas usan `limite` (1 a 200) y, según la ruta, `despues` o `offset`. Envía `version_fila` al editar una ficha o resolver una operación que usa control de concurrencia. Ante 409 vuelve a consultar el registro.
- **Archivos.** Las descargas requieren la sesión que tenga acceso. El cliente retorna un `Blob`, que puedes descargar con `URL.createObjectURL`.

## Rutas principales

Todas las rutas de la tabla tienen prefijo `/api`.

| Módulo | Rutas | Campos relevantes |
| --- | --- | --- |
| Sesión | `GET /auth/csrf`, `POST /auth/login`, `GET/PATCH /auth/yo`, `POST /auth/contrasena`, `POST /auth/logout` | Para cambiar clave, enviar `actual` y `nueva`. |
| Usuarios y acceso | `GET/POST /admin/usuarios`, `PATCH /admin/usuarios/{id}`, `POST /admin/usuarios/{id}/contrasena`, `/{archivar\|restaurar}`, `GET/POST /admin/usuarios/{id}/asignaciones`, `POST /admin/usuarios/{id}/asignaciones/{asignacion}/revocar` | `perfil_id`, `unidad_id`, `incluye_descendientes`, vigencia opcional. |
| Perfiles y bitácora | `GET/POST /admin/perfiles`, `PUT /admin/perfiles/{id}`, `POST /admin/perfiles/{id}/{archivar\|restaurar}`, `GET /admin/perfiles/{id}/permisos`, `PUT /admin/perfiles/{id}/permisos/{modulo}/{accion}`, `GET /admin/auditoria` | `habilitado` y, al revocar un permiso, `motivo`. |
| Catálogos | `GET/POST /catalogos/{recurso}`, `GET/PATCH /catalogos/{recurso}/{clave}`, `POST /catalogos/{recurso}/{clave}/{archivar\|restaurar}` | Recursos `paises`, `idiomas`, `monedas`, `tipos-identificacion`, `tipos-institucion`, `tipos-bien`, `conceptos-aporte`, `metodos-aporte`, `indicadores`, `cargos`, `ministros`. |
| Vigencia ministerial | `GET/POST /catalogos/ministros/{id}/vigencias`, `POST /catalogos/vigencias-ministro/{id}/archivar` | `fecha_desde`, `fecha_hasta` opcional. |
| Organización e iglesias | `GET/POST /unidades`, `GET/PATCH /unidades/{id}`, `GET /unidades/{id}/historial`, `GET /iglesias`, `POST /unidades/{id}/{mover\|archivar\|restaurar}`, `POST /iglesias/{id}/baja`, `PUT /unidades/{id}/traducciones/{idioma}`, `PUT /unidades/{id}/configuracion` | `nivel` de 1 a 5, `codigo`, `nombre`, `padre_id` y `pais_codigo` para el nivel 2. La baja de iglesia usa la versión del objeto `iglesia`. |
| Feligresía | `GET/POST /feligreses`, `GET/PATCH /feligreses/{id}`, `POST /feligreses/{id}/{situacion\|bautismo}`, `GET /feligreses/{id}/historial` | Para el alta: nombres, apellido paterno, tipo y número de documento, país emisor, país de origen, iglesia y fecha de ingreso. La baja o reincorporación usa `situacion`, `fecha_movimiento`, `motivo` y `version_fila`. |
| Currículum | `GET/POST /feligreses/{id}/curriculo/{tipo}`, `PATCH /feligreses/{id}/curriculo/{tipo}/{item}`, `POST /feligreses/{id}/curriculo/{tipo}/{item}/{archivar\|restaurar}` | Tipos `familiares`, `estudios`, `experiencias`, `capacitaciones`. |
| Traslados | `GET/POST /traslados`, `GET /traslados/{id}`, `POST /traslados/{id}/resolver` | `iglesia_origen_id`, `iglesia_destino_id`, `feligreses` (lista de IDs); para resolver, `estado`, `version_fila` y `motivo` al rechazar o cancelar. |
| Instituciones y patrimonio | `GET/POST /instituciones`, `GET/PATCH /instituciones/{id}`, acciones `archivar` y `restaurar`; `GET/POST /bienes`, `GET/PATCH /bienes/{id}`, `POST /bienes/{id}/movimientos` | La transferencia incluye `iglesia_destino_id`; `tipo` también admite liquidación, devolución o baja. |
| Aportes | `GET/POST /aportes`, `GET /aportes/{id}`, `POST /aportes/{id}/anular` | `feligres_id`, `iglesia_receptora_id`, `concepto`, `monto`, `fecha_aporte`. Opcional `Idempotency-Key` como UUID. |
| Misión | `GET/POST /actividades`, `GET/PATCH /actividades/{id}`, acciones `archivar` y `restaurar` | `iglesia_id`, `periodo_inicio`, `periodo_tipo` (`MENSUAL` o `TRIMESTRAL`), métricas y `indicadores` como objeto. |
| Elecciones | `GET/POST /elecciones`, `GET /elecciones/{id}`, acciones `archivar` y `restaurar`, `POST /elecciones/{id}/oficiales`, `POST /elecciones/{id}/oficiales/{oficial}/cese` | Elección con `unidad_id`, `fecha_eleccion`, `fecha_desde`, `fecha_hasta`. Oficial con `cargo_id`, `feligres_id`, `fecha_inicio`. |
| Importaciones | `GET /importaciones/plantillas/{codigo}`, `POST /importaciones`, `GET /importaciones`, `GET /importaciones/{id}`, `POST /importaciones/{id}/{confirmar\|cancelar}` | Multipart `tipo`, `unidadId`, `archivo` XLS o XLSX. Hasta 5 MB y 2000 filas. Los errores se consultan por fila. |
| Reportes | `GET /reportes/{codigo}`, `POST /reportes/{codigo}/exportaciones`, `GET /reportes/exportaciones/{id}/archivo` | `unidad_id` obligatorio, según reporte `desde`, `hasta`, `corte`, `condicion`, `situacion`, `nivel`. Exportar con `{"formato":"XLSX","filtros":{"unidad_id":1}}` o formato `PDF`. |
| Documentos | `POST /documentos`, `GET /documentos/{id}/archivo`, `POST /documentos/{id}/anular` | `tipo` y `referencia_id`. Tipos `CONSTANCIA_APORTE`, `CERTIFICADO_BAUTISMO`, `CARTA_TRASLADO`, `ACTA_ELECCION`. |

Reportes disponibles: `FELIGRESIA`, `CONDICION`, `MISION_TRIMESTRAL`, `MISION_SEMESTRAL`, `OFICIALES`, `APORTES`. Importaciones disponibles: `FELIGRESES`, `CARGOS`, `IGLESIAS`, `FAMILIARES`, `ESTUDIOS`, `EXPERIENCIA_LABORAL`, `CAPACITACIONES`. La confirmación de un lote necesita los permisos del módulo que recibe los registros, además de los del módulo de importación.

## Operación y verificación

- Usuarios administrativos con varias asignaciones de perfil. El perfil reservado `ROOT` inicial gestiona cuentas, perfiles y auditoría. La aplicación consulta el estado de la cuenta y los permisos vigentes en MySQL. Las credenciales se guardan como hashes PBKDF2 en el servidor, en `IMSSDARM_DATA_DIR`. Las sesiones viven en la instancia de Spring Boot y caducan cuando se reinicia; el cambio de clave invalida el acceso de las sesiones anteriores. Esta configuración se ejecuta en **una instancia**.
- Para HTTPS usa `COOKIE_SECURE=true`. El Compose de desarrollo configura el acceso local. Preserva y respalda el directorio privado de credenciales y documentos junto con MySQL. Para producción configura control de intentos en el proxy y ejecuta las migraciones con una cuenta separada de la cuenta de la aplicación.
- El script `scripts/prueba_api.py` utiliza la biblioteca estándar de Python y necesita una instancia y una base **vacías de prueba**. Ejecuta con `API_URL`, `IMSSDARM_BOOTSTRAP_USER` e `IMSSDARM_BOOTSTRAP_PASSWORD` definidos. Crea registros de prueba y verifica las respuestas esperadas, incluidas las descargas PDF y XLSX.
- En los reportes históricos de feligresía, la pertenencia de la persona y su situación se consultan a la fecha de corte. Los agrupamientos de unidades siguen el árbol organizativo vigente.

## Fuentes oficiales

- [Requisitos de Spring Boot 3.5](https://docs.spring.io/spring-boot/3.5/system-requirements.html)
- [Inicialización de bases de datos con Spring Boot y Flyway](https://docs.spring.io/spring-boot/3.5/how-to/data-initialization.html)
- [Spring Security 6.5 y protección CSRF](https://docs.spring.io/spring-security/reference/6.5/servlet/exploits/csrf.html)
- [Spring Security 6.5 y persistencia de la autenticación](https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/session-management.html)
- [Bloqueos de lectura en MySQL 8.4](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html)
