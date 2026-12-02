# Persistencia local de DemandFlow

Esta guía aplica al cambio `setup-database`; no incorpora funcionalidades de negocio. La aplicación Java se ejecuta en el anfitrión, nunca en Docker. Sin perfil Spring `persistence`, no utiliza BD, secretos ni Docker. El perfil Maven `persistence-it` solicita pruebas y no habilita por sí solo persistencia en la aplicación.

## Estado y responsabilidad del operador

La implementación vigente del catálogo usa V1–V3. Consulta el [control del esquema y arranque del catálogo](#verificación-integrada-y-ejecución-posterior-del-catálogo-grupo-10-2026-11-30) y el [Manual Técnico Evolutivo](technical-manual/README.md) para seguir el código. Los registros por grupo y la comprobación de V1 documentan hitos del incremento.

El 2026-11-24 el usuario aprobó D2 para `postgres:17.12-trixie` y aceptó expresamente sus riesgos residuales solo para el MVP en equipo local de confianza, sin exposición a Internet. El digest evaluado es `postgres@sha256:87c8b42f423b45d5247e6aa8fdb2e7762fec164c68a50fe3eb07e7bfcaf4dbcf`. La aprobación no declara la imagen libre de vulnerabilidades ni permite cambiarla automáticamente. Véanse el [informe de seguridad](../../openspec/changes/archive/2026-11-25-setup-database/image-security-review.md) y las [evidencias](../../openspec/changes/archive/2026-11-25-setup-database/evidence.md) para el progreso verificable.

El usuario administra la creación, puesta en marcha y detención del proyecto permanente `demandflow-local`, su carpeta de datos y sus credenciales. Los comandos siguientes son instrucciones para ejecución manual; prepararlos no acredita haberlos ejecutado. El agente no crea ese entorno ni genera sus secretos. Compose identifica un proyecto y un servicio, no un contenedor con nombre fijo: no añadir `container_name` ni añadir un volumen administrado de datos.

`ComposePersistenceIT` usa proyectos temporales distintos: se verificaron recreación, restauración y limpieza con la imagen aprobada. El estado de las verificaciones integradas se registra en las evidencias. Iniciar el entorno permanente manualmente no sustituye esas pruebas ni constituye una aprobación de cierre.

## Preparación

Requisitos: Java 21, Maven Wrapper 3.9.11 del repositorio, Docker Desktop en modo Linux y contexto local, Docker Compose con `up --wait --wait-timeout`. Conservar Spring Boot 4.1.2 y PostgreSQL `postgres:17.12-trixie`. Revisar vulnerabilidades antes de actualizar; no sustituir versiones aprobadas silenciosamente.

Solo el operador, desde PowerShell en la raíz del repositorio y después de resolver la revisión de seguridad, crea secretos locales distintos, sin mostrarlos. El bloque siguiente no se ejecutó durante esta revisión. No sobrescribir un directorio existente: sus contraseñas pueden corresponder a un volumen ya inicializado.

```powershell
if (Test-Path .secrets) { throw 'Revisar los secretos existentes; no sobrescribirlos' }
New-Item -ItemType Directory .secrets/bootstrap,.secrets/spring | Out-Null
$localAccount = "$env:USERDOMAIN\$env:USERNAME"
icacls .secrets /inheritance:r /grant:r "${localAccount}:(OI)(CI)F"
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron restringir los permisos; no generar secretos' }
foreach ($secretFile in @('bootstrap/postgres.password','spring/spring.flyway.password','spring/spring.datasource.password')) {
    $randomBytes = New-Object byte[] 32
    $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
    $generator.GetBytes($randomBytes)
    $generator.Dispose()
    [IO.File]::WriteAllText((Join-Path "$PWD/.secrets" $secretFile), [Convert]::ToBase64String($randomBytes))
}
git check-ignore .secrets/bootstrap/postgres.password .secrets/spring/spring.flyway.password .secrets/spring/spring.datasource.password
```

`.env.example` documenta puerto, ruta de secretos y `DEMANDFLOW_DATA_DIR`, sin valores de contraseña. `DEMANDFLOW_SECRETS_DIR` apunta al directorio padre de `bootstrap/` y `spring/`. Los secretos Compose se montan bajo `/run/secrets/`; Java desde el IDE lee los archivos del anfitrión bajo `spring/`. No copiar secretos a recursos Java, argumentos, URL, volcados de configuración o incidencias.

## Docker y conservación del entorno

El estándar permanente es `D:\DOCKER_DATA\POSTGRES_DATA`. Preparar la carpeta es una acción manual del operador; este cambio no crea ni inspecciona sus datos. No inicializar una carpeta con datos de otro clúster/versiones ni sobrescribir contenido. La sustitución del volumen administrado por un bind mount **no migra** datos existentes: conservar cualquier volumen anterior y usar respaldo/restauración explícitos en una copia separada antes de cambiar de origen. No copiar archivos de un clúster activo ni borrar el origen para resolver un fallo.

Comprobar antes el puerto; si está ocupado, elegir otro libre y comunicarlo también a Java. No detener el servicio que lo ocupa.

Antes de `up`, consultar `docker context show` y `docker context inspect` para confirmar un daemon local; revisar los recursos ya existentes con `docker compose -p demandflow-local ps -a` e inspeccionar manualmente la carpeta de datos elegida. Si contiene datos o hay un estado inesperado, conservarlos y revisar su identidad, versión y secretos correspondientes. No asumir que se trata de una instalación nueva.

```powershell
Get-NetTCPConnection -LocalPort 5432 -State Listen -ErrorAction SilentlyContinue
$env:DEMANDFLOW_DB_PORT = '5432'
$env:DEMANDFLOW_SECRETS_DIR = (Join-Path (Get-Location).Path '.secrets').Replace('\', '/')
docker compose -p demandflow-local config --quiet
if ($LASTEXITCODE -ne 0) { throw 'Configuración Compose inválida; no iniciar' }
docker compose -p demandflow-local up --wait --wait-timeout 120
if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL no disponible; no iniciar Java' }
docker compose -p demandflow-local ps
```

Comprobar `$LASTEXITCODE` después de cada comando Docker; ante un código distinto de cero detener el procedimiento y diagnosticar. `config --quiet` valida el modelo sin crear recursos ni mostrar valores; no prueba la existencia/utilidad de todos los secretos ni la disponibilidad del servidor. Usar siempre la raíz del repositorio, el mismo proyecto y las mismas variables. `.env.example` sirve de referencia para puerto/ruta; no copiar contraseñas allí. Las variables de esta terminal prevalecen sobre `.env` para Compose y también llegan al proceso Java.

Solo se publica `127.0.0.1:<puerto>:5432`. El bind mount usa por defecto **`D:\DOCKER_DATA\POSTGRES_DATA`** en Windows, representado como `D:/DOCKER_DATA/POSTGRES_DATA` en Compose, y se monta en `/var/lib/postgresql/data`. `DEMANDFLOW_DATA_DIR` permite indicar otra ruta absoluta mediante el entorno o `.env`; Java no utiliza esta variable. El operador debe preparar y revisar esa carpeta antes de `up`: `create_host_path: false` impide que Compose la cree accidentalmente. Docker Desktop debe tener acceso a la unidad y PostgreSQL debe poder inicializar/usarla con sus permisos; un fallo de montaje/permisos requiere detenerse y diagnosticar, sin borrar datos. No usar `docker system prune`, `docker volume prune`, operaciones globales ni `down --volumes` en desarrollo. No cambiar imágenes o volúmenes ajenos.

La imagen crea la base `demandflow` y el administrador `postgres`. El bootstrap crea `demandflow_migrator`, `demandflow_app` e `infra` solo si el directorio de datos está vacío. El migrador posee `infra` y puede crear el namespace de aplicación; runtime solo conecta y recibirá USAGE de ese namespace mediante V1. Nunca utilizar administrador para Java. Cambiar archivos de secretos **no** cambia las contraseñas ya almacenadas: una rotación requiere intervención administrativa explícita y sincronización de consumidores, conservando la carpeta de datos.

El healthcheck comprueba disponibilidad TCP; no demuestra autenticación, permisos ni migraciones. Los errores del bootstrap se limitan a mensajes fijos sin SQL/secretos. Un directorio parcialmente inicializado requiere diagnóstico; no borrarlo automáticamente para hacer desaparecer el fallo.

## Construcción y modo predeterminado

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
java -jar target/demandflow-0.0.1-SNAPSHOT.jar
```

Arranca en `127.0.0.1:8080` sin BD ni Docker. Detener Java con Ctrl+C. El esqueleto puede responder 404 en `/`; eso no implica un fallo de arranque. Las pruebas de integración se solicitan explícitamente con `mvnw.cmd -Ppersistence-it verify` y requieren Docker local; un prerrequisito ausente debe producir fallo, no éxito por pruebas omitidas.

## Activación explícita y evolución técnica

Después de preparar secretos y esperar PostgreSQL con Compose, en la misma terminal:

```powershell
$env:DEMANDFLOW_DB_PORT = '5432' # Usar el puerto realmente elegido para Compose.
$env:DEMANDFLOW_SECRETS_DIR = (Join-Path (Get-Location).Path '.secrets').Replace('\', '/')
java -jar target/demandflow-0.0.1-SNAPSHOT.jar --spring.profiles.active=persistence
```

En el IDE, establecer esas dos variables en la configuración de ejecución y añadir `--spring.profiles.active=persistence` a los argumentos. Java no carga `.env`; la ruta es la del anfitrión y el configtree `spring/` es obligatorio. No pasar contraseñas por argumentos ni por URL. La mera presencia de secretos o de una URL no activa el perfil. Para volver al modo sin BD, detener Java y ejecutar el mismo JAR sin el argumento del perfil; esto conserva el estado de PostgreSQL.

Flyway conecta como `demandflow_migrator`, aplica las versiones pendientes de V1–V3 y mantiene `infra.flyway_schema_history`. JPA/Hikari conecta como `demandflow_app`, sin DDL ni acceso al historial. Java nunca importa la contraseña administrativa. V1 crea el esquema `demandflow` y V2/V3 incorporan el catálogo y su auditoría. Hibernate usa `validate` para contrastar las cuatro entidades con el esquema. No hay `schema.sql`/`data.sql`, generación automática, baseline, clean ni repair automáticos. El [capítulo de persistencia](technical-manual/persistencia.md) describe el modelo y los privilegios.

El segundo arranque valida y conserva V1; las correcciones de versiones ya aplicadas requieren una nueva migración. No editar V1 para reparar un entorno compartido. Tras un error, comprobar catálogo e historial antes de reintentar: una salida fallida no implica que ninguna versión anterior haya quedado confirmada. No existe rollback global de la cadena.

## Comprobación manual de la integración

**Registro del alcance histórico de setup-database.** Esta comprobación describe el estado inicial con V1 aislada. Para el esquema actual usa las expectativas de V1–V3 en la [verificación integrada del catálogo](#verificación-integrada-y-ejecución-posterior-del-catálogo-grupo-10-2026-11-30).

Realizar estos pasos después de resolver la revisión de seguridad y de que el operador haya iniciado PostgreSQL. Mantener Java en una terminal y las comprobaciones en otra, ambas en la raíz del repositorio. Repetir en la segunda terminal las dos variables no secretas de puerto/ruta; una nueva terminal o el IDE no heredan los cambios de la primera.

1. Construir con `mvnw.cmd package` y exigir código cero. No necesita Docker ni activa persistencia. Iniciar el JAR con el perfil `persistence` como se indica arriba, usando el puerto PostgreSQL realmente publicado. Si 8080 está ocupado, elegir un puerto Java libre mediante `--server.port=<puerto>` sin modificar `server.address` ni detener otros servicios.
2. Consultar `docker compose -p demandflow-local port postgres 5432`: debe informar exclusivamente `127.0.0.1:<puerto-elegido>`. Consultar `docker compose -p demandflow-local images` y `docker image inspect postgres:17.12-trixie --format '{{json .RepoDigests}}'`; registrar el digest efectivo y contrastarlo con el informe de seguridad. Un digest distinto requiere revisión, aunque el tag coincida. No descargar ni sustituir imágenes para eludir hallazgos.
3. Exigir que Java permanezca vivo y muestre `Started DemandFlowApplication` después de inicializar la persistencia. Los loggers JPA/Flyway están restringidos: su silencio no prueba fallo ni éxito. Comprobar `curl.exe -s -o NUL -w '%{http_code}' http://127.0.0.1:8080/` (o el puerto Java elegido): el esqueleto puede responder 404. Una respuesta HTTP por sí sola no acredita conexión ni privilegios.
4. Identificar el PID de esa JVM y comprobar su listener con `Get-NetTCPConnection -OwningProcess <PID> -State Listen`: debe ser `127.0.0.1` en el puerto elegido. No confundirlo con otro proceso ya iniciado. Inspeccionar el montaje con `docker inspect <ID-del-contenedor> --format '{{json .Mounts}}'`, obteniendo el ID de `docker compose -p demandflow-local ps -q postgres`: el montaje debe ser de tipo `bind`, apuntar a la carpeta anfitrión elegida y terminar en `/var/lib/postgresql/data` (Docker Desktop puede representar la ruta con su prefijo interno). No debe ser un volumen administrado. No inspeccionar ni compartir variables de entorno completas.
5. Ejecutar la consulta técnica siguiente por el socket administrativo local del contenedor. No introduce ni imprime contraseñas. Confirma catálogo e historial; Java usa exclusivamente las dos cuentas configuradas, nunca esa sesión administrativa.

```powershell
@'
SHOW server_version;
SELECT rolname, rolsuper, rolcreatedb, rolcreaterole, rolreplication, rolbypassrls
FROM pg_roles WHERE rolname IN ('demandflow_migrator', 'demandflow_app') ORDER BY rolname;
SELECT nspname, pg_get_userbyid(nspowner) AS owner, nspacl
FROM pg_namespace WHERE nspname IN ('infra', 'demandflow') ORDER BY nspname;
SELECT has_schema_privilege('demandflow_app', 'demandflow', 'USAGE') AS app_usage,
       has_schema_privilege('demandflow_app', 'demandflow', 'CREATE') AS app_create,
       has_schema_privilege('demandflow_app', 'infra', 'USAGE') AS history_schema_usage,
       has_table_privilege('demandflow_app', 'infra.flyway_schema_history', 'SELECT') AS history_select,
       has_database_privilege('demandflow_app', 'demandflow', 'TEMP') AS app_temp;
SELECT installed_rank, version, description, checksum, installed_on, success
FROM infra.flyway_schema_history ORDER BY installed_rank;
SELECT schemaname, tablename FROM pg_tables
WHERE schemaname IN ('infra', 'demandflow') ORDER BY schemaname, tablename;
'@ | docker compose -p demandflow-local exec -T postgres psql -X --no-password -U postgres -d demandflow -v ON_ERROR_STOP=1
if ($LASTEXITCODE -ne 0) { throw 'Comprobación técnica fallida; detener y diagnosticar' }
```

Esperado: PostgreSQL 17.12; ambos roles sin atributos administrativos; ambos esquemas propiedad de `demandflow_migrator`; `app_usage=true` y las otras cuatro comprobaciones de permisos `false`; V1 exitosa; única tabla `infra.flyway_schema_history`. V1 deja `demandflow` vacío y sin ACL PUBLIC. Estos resultados se esperan del diseño y de pruebas previas aisladas; todavía no se observaron en el entorno permanente. No ejecutar SQL de denegación deliberada ni fixtures V2 sobre desarrollo.

Guardar la salida técnica saneada antes de detener Java con Ctrl+C. Iniciar de nuevo el mismo JAR con el perfil, repetir la consulta y comparar V1: misma versión, checksum, orden y fecha de instalación; sin tablas nuevas. Registrar hora, comandos, códigos y resultado observado sin secretos. Ante diferencia, detener y revisar; no editar historial, activar `repair`, `baseline`, `clean` ni cambiar V1. El segundo arranque manual complementa las pruebas existentes; la recreación/restauración ya se comprobó exclusivamente sobre proyectos temporales.

## Detención y recuperación del operador

Detener primero Java con Ctrl+C. `docker compose -p demandflow-local stop` detiene PostgreSQL conservando el contenedor y los archivos anfitrión. `docker compose -p demandflow-local down` retira contenedor/red del proyecto y conserva los archivos de la carpeta anfitrión; al volver a `up --wait --wait-timeout 120` se vuelve a montar la misma carpeta y no se repite el bootstrap. No añadir `--volumes` ni ejecutar limpieza global. Volver al arranque Java sin perfil conserva el esquema y no requiere reiniciar PostgreSQL.

Si falla el bootstrap, conservar directorio y secretos, detener Java y revisar estado/logs localmente sin publicar contenido sensible. Inventariar roles, `infra` e historial con administración explícita antes de reintentar; un directorio de datos no vacío impide que initdb.d vuelva a ejecutarse automáticamente. No reejecutar el bootstrap ni recrear roles sobre datos existentes para ocultar el problema.

La rotación requiere detener Java, respaldar, cambiar administrativamente la contraseña de la cuenta afectada mediante un cliente interactivo seguro (por ejemplo `psql` y su comando `\password`, sin SQL con contraseñas en argumentos/historial), actualizar únicamente el archivo correspondiente protegido y renovar los consumidores/montajes cuando sea necesario. Validar de nuevo el arranque; no cambiar solo el archivo esperando que PostgreSQL actualice el rol. No repetir el generador inicial sobre `.secrets` existente.

Para la sesión de rotación, el operador puede usar `docker compose -p demandflow-local exec postgres psql -X -U postgres -d demandflow`. Dentro de psql, ejecutar `\password demandflow_app`, `\password demandflow_migrator` o `\password postgres` únicamente para la cuenta elegida; introducir el valor en los prompts, salir con `\q` y actualizar su archivo protegido correspondiente. No guardar la contraseña en un comando `ALTER ROLE`, en `.env` ni en el historial del shell. Recrear los montajes de secretos cuando corresponda conserva el directorio y no repite initdb.d. Probar la cuenta afectada mediante el arranque y las verificaciones de esta guía antes de continuar.

Antes de datos relevantes, obtener respaldo lógico de `demandflow` con `pg_dump` 17 en formato custom, almacenarlo fuera del repositorio y de `target/` con acceso restringido, y conservar de forma segura el procedimiento de aprovisionamiento de roles. No exportar hashes/contraseñas con volcados globales para adjuntarlos como evidencia. En PowerShell evitar redirección de un dump binario por la canalización de texto: usar archivo del cliente y copia binaria. Restaurar con roles ya aprovisionados en otro proyecto/directorio aislado de la misma plataforma, conservar propietarios/ACL/historial y contrastar catálogo y dos arranques Java antes de considerar válido el respaldo. No restaurar con `--clean` sobre desarrollo. El ensayo aislado técnico ya demostró esos controles; no acredita la recuperación de datos de negocio futuros ni reemplaza probar cada respaldo relevante.

### Respaldo manual

Con Java detenido, desde la raíz y con las variables de ruta/puerto de desarrollo establecidas, el operador prepara un directorio externo protegido. Los siguientes comandos no se ejecutan automáticamente sobre desarrollo:

```powershell
$backupRoot = (Resolve-Path -LiteralPath (Read-Host 'Directorio externo existente y protegido para respaldos')).Path
if ($backupRoot.StartsWith((Get-Location).Path, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Elegir un directorio fuera del repositorio y de target'
}
$backupName = 'demandflow-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [Guid]::NewGuid().ToString('N') + '.dump'
$backupPath = Join-Path $backupRoot $backupName
$sourceContainer = docker compose -p demandflow-local ps -q postgres
if ($LASTEXITCODE -ne 0 -or $sourceContainer -notmatch '^[0-9a-f]{12,64}$') { throw 'Identificar el contenedor de desarrollo antes de respaldar' }
docker compose -p demandflow-local exec -T postgres pg_dump -U postgres -d demandflow --format=custom "--file=/tmp/$backupName"
if ($LASTEXITCODE -ne 0) { throw 'Respaldo fallido; no considerarlo válido' }
docker cp "${sourceContainer}:/tmp/$backupName" $backupPath
if ($LASTEXITCODE -ne 0) { throw 'Copia binaria fallida; conservar y diagnosticar el origen' }
Get-FileHash -LiteralPath $backupPath -Algorithm SHA256
```

El dump guarda datos, propietarios y ACL de la base, pero no aprovisiona roles ni contraseñas del clúster. Conservar por separado los archivos protegidos y el procedimiento de bootstrap. El archivo temporal dentro del contenedor tiene un nombre único; el operador puede retirarlo después de verificar copia/hash, sin tocar datos ni volumen. Un hash solo comprueba identidad de la copia; no demuestra restauración.

### Restauración manual en una copia aislada

El destino debe ser un proyecto nuevo y una carpeta vacía independiente, nunca desarrollo. Mantener la ruta de secretos protegida para que el bootstrap aprovisione los mismos nombres de roles; no ejecutar el generador sobre secretos existentes. Conservar `$backupPath` del respaldo anterior y el puerto de desarrollo para recuperarlo después:

```powershell
$developmentPort = $env:DEMANDFLOW_DB_PORT
$developmentDataDir = $env:DEMANDFLOW_DATA_DIR
$restoreProject = 'demandflow-recovery-' + [Guid]::NewGuid().ToString('N')
if ($restoreProject -notmatch '^demandflow-recovery-[0-9a-f]{32}$') { throw 'Destino de recuperación inválido' }
$env:DEMANDFLOW_DB_PORT = '0'
$recoveryRoot = (Resolve-Path -LiteralPath (Read-Host 'Directorio externo protegido para la copia aislada; nunca D:\DOCKER_DATA')).Path
$recoveryPath = Join-Path $recoveryRoot $restoreProject
if ($recoveryPath.StartsWith('D:\DOCKER_DATA', [StringComparison]::OrdinalIgnoreCase)) { throw 'No restaurar sobre el almacenamiento permanente' }
if (Test-Path -LiteralPath $recoveryPath) { throw 'Elegir una carpeta de recuperación nueva' }
New-Item -ItemType Directory -Path $recoveryPath | Out-Null
$env:DEMANDFLOW_DATA_DIR = $recoveryPath.Replace('\', '/')
docker compose -p $restoreProject config --quiet
if ($LASTEXITCODE -ne 0) { throw 'Configuración de recuperación inválida' }
docker compose -p $restoreProject up --wait --wait-timeout 120
if ($LASTEXITCODE -ne 0) { throw 'Destino no disponible; no restaurar' }
$restoreContainer = docker compose -p $restoreProject ps -q postgres
if ($LASTEXITCODE -ne 0 -or $restoreContainer -notmatch '^[0-9a-f]{12,64}$') { throw 'Destino no identificado' }
docker inspect $restoreContainer --format '{{json .Config.Labels}}'
docker inspect $restoreContainer --format '{{json .Mounts}}'
# Verificar que las etiquetas/montaje pertenecen únicamente a $restoreProject antes de seguir.
docker cp $backupPath "${restoreContainer}:/tmp/demandflow-restore.dump"
if ($LASTEXITCODE -ne 0) { throw 'No se pudo copiar el respaldo' }
docker compose -p $restoreProject exec -T postgres pg_restore -U postgres -d demandflow --clean --if-exists --exit-on-error /tmp/demandflow-restore.dump
if ($LASTEXITCODE -ne 0) { throw 'Restauración fallida; conservar origen y diagnosticar la copia' }
$restoredBinding = docker compose -p $restoreProject port postgres 5432
if ($LASTEXITCODE -ne 0 -or $restoredBinding -notmatch '^127\.0\.0\.1:[0-9]+$') { throw 'Publicación de recuperación inesperada' }
$env:DEMANDFLOW_DB_PORT = ($restoredBinding -split ':')[-1]
```

Ejecutar contra `$restoreProject` la consulta técnica anterior (sustituir únicamente `-p demandflow-local`), comparar propietarios, permisos efectivos e historial con el origen y realizar dos arranques del JAR con `persistence` y el puerto restaurado. `nspacl=NULL` puede representar los permisos predeterminados: comparar privilegios efectivos o `coalesce(nspacl, acldefault('n', nspowner))`, sin inventar diferencias de seguridad. No usar `--no-owner`/`--no-acl` para hacer pasar la restauración. Ante una discrepancia, detener Java y revisar la copia, conservando el respaldo y el origen.

Al terminar, detener Java y ejecutar `docker compose -p $restoreProject down` para conservar la copia y su carpeta; restablecer `$env:DEMANDFLOW_DB_PORT = $developmentPort` y `$env:DEMANDFLOW_DATA_DIR = $developmentDataDir` antes de volver a desarrollo. La eliminación de una copia requiere identificar expresamente su proyecto y ruta; no usar limpieza global ni eliminar desarrollo. El ensayo automático equivalente usa exclusivamente datos técnicos: `mvnw.cmd -Ppersistence-it '-Dit.test=ComposePersistenceIT' verify`. Sus proyectos aleatorios y secretos son exclusivos; cada origen/restauración recibe su propio `DEMANDFLOW_DATA_DIR` dentro del TempDir de JUnit. Compose elimina solo sus contenedores/redes; JUnit limpia únicamente su carpeta temporal. No usa rutas de D:/DOCKER_DATA ni secretos permanentes.

## Límites y diagnóstico

Ambas conexiones JDBC usan `connectTimeout=5`, `loginTimeout=5`, `socketTimeout=15` y `cancelSignalTimeout=2` segundos. Hikari limita adquisición a 5000 ms y validación a 2000 ms; `initializationFailTimeout=1` exige fallo inicial, pero no promete un arranque completo en 1 ms. Ambos roles tienen `statement_timeout=15s` y `lock_timeout=5s`; Flyway usa cero reintentos de conexión y tres de bloqueo. Las pruebas exigen disponibilidad o salida espontánea fallida antes de 75 s y cierre ordinario antes de 10 s. Son límites nativos y un criterio de prueba; no hay supervisor global de la JVM.

Los errores de propiedades vacías, conexión rechazada/no disponible o inicialización de migraciones detienen el arranque; no hay fallback sin BD. Revisar primero perfil, ruta y existencia de archivos, puerto publicado, healthcheck y sincronización de contraseñas con los roles existentes. El healthcheck no comprueba credenciales. Para checksum divergente o SQL fallido, consultar el historial mediante administración local y revisar la migración sin activar debug ni imprimir configuración, URL o secretos. Los loggers de infraestructura se restringen y el reporte ofrece categorías saneadas; conservar ese nivel al compartir diagnósticos.

El reporte distingue `configuration incomplete`, `database connection unavailable or rejected`, `migration validation failed` y `migration execution failed`; estas dos últimas categorías no autorizan repair ni edición de versiones aplicadas. Un directorio configtree ausente también es configuración incompleta. Hibernate puede sustituir la causa de autenticación por un fallo de metadata: revisar la sincronización de la cuenta runtime, sin fijar un dialecto para ocultar la falta de conexión.

La revisión de la imagen y sus límites se registra en [image-security-review.md](../../openspec/changes/archive/2026-11-25-setup-database/image-security-review.md). Los resultados de arranque y privilegios no sustituyen esa revisión ni aprueban excepciones de seguridad.

## Ampliación operativa de manage-tariffs: V2 y V3

Esta sección amplía acumulativamente la base técnica V1 descrita anteriormente. Corresponde al modelo físico del catálogo de HU-001/002, según `openspec/changes/manage-tariffs/design.md` (T2/T5/T8/T9) y las tareas 2.1–2.4 de `openspec/changes/manage-tariffs/tasks.md`. No acredita todavía entidades JPA, casos de uso, pantallas ni los controles web de grupos posteriores. Los resultados reales y observaciones de seguridad se conservan en `openspec/changes/manage-tariffs/evidence.md`; no se declaran resueltos los avisos ni se aceptan riesgos adicionales.

### Migraciones y privilegios de objetos

Las migraciones productivas de `src/main/resources/db/migration/` son:

| Versión | Efecto |
|---|---|
| `V1__initialize_application_namespace.sql` | Namespace, propiedad y USAGE originales; archivo e historial inmutables |
| `V2__create_tariff_catalog.sql` | `tariff_period`, `requirement_type` y `hourly_rate`; tipos fijos Soporte/Feature, checks, FKs, unicidad global y exclusión GiST inclusiva, incluso para períodos inactivos |
| `V3__create_catalog_audit.sql` | `catalog_audit_event`, FKs/checks/índices de auditoría y grants explícitos de tablas, columnas y secuencias |

Las cuatro tablas pertenecen a `demandflow_migrator` en `demandflow`; `infra.flyway_schema_history` permanece separado. No se añaden extensiones, tablas de demandas, tarifas automáticas ni datos de ejemplo. Las tarifas usan NUMERIC(15,2); esa columna no sustituye la futura validación de escala de entrada, porque PostgreSQL puede convertir decimales antes de comprobar restricciones. Las etiquetas no son únicas y la disponibilidad efectiva de tarifas no se almacena en una columna.

| Objeto | Operaciones runtime autorizadas |
|---|---|
| Períodos | SELECT; INSERT sin id; UPDATE de etiqueta, fechas, estado y versión |
| Tarifas | SELECT; INSERT sin id; UPDATE solo de valor, estado y versión; tipo/período inmutables |
| Tipos fijos | SELECT exclusivamente |
| Auditoría | SELECT e INSERT sin id; sin UPDATE, DELETE o TRUNCATE |
| Secuencias de identidad necesarias | USAGE, sin permiso de setval |

Runtime no recibe propiedad, CREATE, DELETE de negocio ni acceso a `infra`; no hay grants globales o por defecto para objetos futuros. No resolver un error 42501 concediendo superusuario, propietario o permisos generales. Append-only protege los flujos ordinarios y los permisos runtime; no promete inviolabilidad frente al propietario/administrador. La escritura transaccional de eventos desde casos de uso sigue en su grupo de implementación.

### Verificación aislada y disponibilidad JDBC de prueba

El siguiente comando fue verificado para esta etapa y usa solo contenedores temporales, secretos sintéticos y TempDir. No requiere arrancar `demandflow-local`, modificar `.secrets` ni preparar la carpeta permanente:

```powershell
.\mvnw.cmd -B -Ppersistence-it '-Dit.test=MigrationEvolutionIT,PostgresReadinessIT,PersistenceSupportIT,BootstrapIT,NativeFailureIT,CatalogSchemaIT,CatalogAuditSchemaIT' verify
```

Requiere Java 21, Docker de prueba accesible e imagen aprobada `postgres:17.12-trixie`. Surefire ejecuta las unitarias; Failsafe ejecuta únicamente las IT seleccionadas. Los reportes quedan en `target/surefire-reports/` y `target/failsafe-reports/`, sin versionarlos ni copiar logs completos con información sensible. La selección verifica base vacía y evolución V1→V2/V3, repetición, checksums, rollback de V3/V4, esquema/permisos, bootstrap, límites nativos y soporte técnico V1 sin JPA. No equivale a aprobar la suite completa heredada ni las funciones pendientes de otros grupos.

`PostgresTestSupport` espera consultas JDBC autenticadas con migrador y runtime, no solo puerto abierto: plazo de prueba 120 s, sondeo condicionado cada 100 ms y consulta `select current_user, 1`. Los límites nativos de conexión/login/socket/cancelación y consulta del sondeo son de 1 s y pertenecen solo a pruebas. Únicamente 57P03/08001/08006 permiten seguir esperando; autenticación, SQL y estados desconocidos fallan de inmediato. Un plazo agotado falla, sin omitir la prueba ni conectar a desarrollo. Los timeouts productivos documentados arriba no cambian. No añadir pausas fijas, reintentos de migraciones ni usar la BD permanente para evitar fallos de preparación.

### Aplicación futura sobre la base permanente

Las pruebas anteriores no aplican V2/V3 al entorno permanente ni autorizan hacerlo. Antes de esa operación se requiere autorización operativa separada, revisión del incremento y de sus observaciones de seguridad, identificación del destino y un respaldo recuperable verificado según los procedimientos de esta guía. Conservar PostgreSQL 17.12-trixie, el proyecto/contenedor, secretos externos, separación de cuentas y `D:/DOCKER_DATA/POSTGRES_DATA`; no reinicializar, trasladar ni recrear almacenamiento o bootstrap.

Cuando esa operación se autorice, el arranque explícito con `persistence` y las mismas credenciales externas aplica versiones pendientes con la cuenta migradora antes de validar JPA. El modo predeterminado sigue sin BD ni migraciones; una URL presente no lo activa. Hibernate conserva `validate`, sin DDL automático, y Open Session in View sigue deshabilitado. El operador debe contrastar historial/checksums, propietarios, restricciones y privilegios efectivos con el modelo aprobado, sin imprimir secretos o cadenas JDBC completas. No ejecutar las comprobaciones antiguas de «namespace vacío» como expectativa del esquema V2/V3.

Cada versión confirma su propia transacción: un fallo de V3 puede dejar V2 confirmada y sus tipos fijos, pero debe revertir la tabla/grants de V3 y no producir un arranque disponible. No interpretar ausencia de éxito como ausencia de cambios anteriores, ni un puerto abierto/healthcheck como prueba de migración o permisos. Detener Java, conservar estado y diagnosticar; no continuar con un esquema parcial ni recurrir a un modo alternativo sin BD.

### Diagnóstico y recuperación de migraciones

Ante errores, revisar localmente perfil, archivos externos, puerto y disponibilidad JDBC. Después, con una cuenta autorizada, revisar el historial de `infra`, versiones/checksums y objetos/ACL efectivos. Una violación de exclusión 23P01 o unicidad 23505 corresponde a sus restricciones, una FK 23503 a integridad referencial y 42501 a permisos. El catálogo ya traduce los conflictos reconocidos y devuelve errores seguros, como se explica en [presentación web](technical-manual/presentacion-web.md#cómo-termina-un-post). No activar logging SQL o publicar mensajes crudos para resolverlos.

No editar V1 ni migraciones ya aplicadas, borrar versiones del historial, activar repair/baseline/out-of-order o saltar versiones fallidas. Corregir archivos aún no aplicados solo dentro de la revisión autorizada; para versiones aplicadas preparar una nueva migración correctiva aprobada. Los fixtures V4 de `src/test/resources/migrations/` son exclusivamente de pruebas y no se copian a producción.

Preferir recuperación hacia adelante, conservando tablas y auditoría. Volver al artefacto anterior no revierte el esquema ni garantiza compatibilidad: ensayarlo en una copia aislada antes de considerarlo una recuperación válida. Si se requiere restaurar, hacerlo mediante operador autorizado y respaldo verificado en un destino independiente con roles, propietarios, ACL e historial conservados. No hay migración down destructiva ni limpieza/recreación automática del entorno permanente.

### Registro del catálogo bajo el perfil persistence (grupo 3)

**Registro histórico del grupo 3.** El estado integrado posterior incluye los servicios, el escritor y los controladores. Consulta [arranque y configuración](technical-manual/arranque-y-configuracion.md) para el comportamiento vigente.

`src/main/java/io/github/alejorom/demandflow/config/CatalogPersistenceConfiguration.java` concentra el escaneo de componentes, entidades y repositorios de `tariffs` y `audit`, condicionado a `persistence`. El escaneo general excluye esos módulos y conserva los filtros propios de Boot; los futuros servicios, escritor y controladores se registrarán por esta misma entrada. No se implementan esos componentes en el grupo 3. Sin perfil no se registran la configuración ni repositorios o componentes persistentes, incluso si existen URLs JDBC; no hay almacenamiento alternativo en memoria.

Con el perfil se conserva Flyway antes de Hibernate, validación del modelo real sin DDL automático, `open-in-view=false`, SQL init deshabilitado, secretos externos y todos los límites de conexión existentes. Las entidades actuales son `TariffPeriod`, `RequirementType` y `HourlyRate`; auditoría física ya existe por V3, pero su entidad/escritor corresponden al grupo 4. Las pruebas de este grupo no acreditan pantallas ni controles web posteriores.

Las fechas usan LocalDate y JDBC directo del stack aprobado. La validación de T3 toma el rango finito efectivo: pgJDBC 42.7.14 convierte fechas ISO anteriores a -4712-01-01 en -infinity; se rechazan antes de persistir. PostgreSQL admite fechas anteriores, pero no se introduce un transporte de fechas propio para ampliar ese límite. El fin inclusivo debe permitir su sucesor en el daterange existente, por lo que el último fin representable es +5874897-12-30. Son límites técnicos comprobados, sin anualidad ni horizonte funcional arbitrario. Causa, regresión del caso original y resultados se registran acumulativamente en `openspec/changes/manage-tariffs/evidence.md`; V1/V2/V3 permanecen intactas.

### Regresión de esquema real y diagnóstico (manage-tariffs, grupo 9)

La verificación de 9.1 ya compara cuatro entidades JPA y cuatro tablas de negocio más infra.flyway_schema_history, con versiones V1/V2/V3 y privilegios runtime efectivos. Los arranques repetidos conservan todo el historial. Una incompatibilidad de tabla/columna se detecta por Hibernate validate y detiene la aplicación con la categoría segura schema validation failed; no se habilita DDL, fallback ni reparación. Revisar localmente las migraciones aplicadas y la correspondencia del modelo; no compartir SQL/trazas/URL/secretos ni editar versiones aplicadas. Los fallos se provocan exclusivamente en PostgreSQL temporal y no son un procedimiento para alterar desarrollo.

Comando acotado acreditado de 9.1: `mvnw.cmd -B -Ppersistence-it '-Dtest=DefaultStartupTests,PersistenceConfigurationTests' '-Dit.test=PersistenceIT,JarStartupIT,SchemaValidationIT,NativeFailureIT' '-Dspring.profiles.include=' verify`. Las pruebas del JAR conservan límites de disponibilidad/fallo espontáneo de 75 s y cierre ordinario de 10 s, loopback y perfil optativo; sin persistence, aun con URLs presentes, no se registran componentes persistentes ni rutas del catálogo. Resultados y limpieza verificable se acumulan en `openspec/changes/manage-tariffs/evidence.md`. No se ejecuta aquí despliegue sobre la base permanente ni se sustituyen los apartados históricos de esta guía.

### Integridad y alcance de los ensayos de grupo 9

El ensayo de 9.2 comprueba que el JAR contiene exactamente V1/V2/V3, coincide byte a byte con las fuentes y conserva el SHA-256 aprobado de V1, sin fixtures ni secretos. JarFailuresIT usa una copia temporal completa V1–V3 más el fixture V4 de SQL fallido; contrasta el checksum de V1 y SQLSTATE 42883 (función inexistente), sin aceptar como prueba un fallo por esquema de negocio ausente. Las migraciones fuente y los fixtures aprobados permanecen intactos. Comandos/resultados, incluido un error de aserción corregido en la prueba, están en `openspec/changes/manage-tariffs/evidence.md`.

La adaptación de ComposePersistenceIT de 9.3 conserva el ensayo de loopback, bind mount, recreación y restauración con roles/ACL/historial, ampliado al catálogo/auditoría y dos proyectos independientes. A fecha 2026-11-30 está **pendiente de verificación**: ambas ejecuciones se detuvieron antes de up por divergencia entre el digest evaluado 87c8b42f423b45d5247e6aa8fdb2e7762fec164c68a50fe3eb07e7bfcaf4dbcf y el digest devuelto por postgres:17.12-trixie, 97fb53376be3e4fb1a8a61421daa69dcc3bf2fa39bda3259f5245f9a455af1a9. No eliminar ni actualizar automáticamente esa aserción; requiere revisión de imagen y decisión humana. No se acreditan todavía recreación, restauración o rechazo deliberado de prerrequisito en el modelo nuevo. Los procedimientos históricos anteriores no se alteran ni esta sección autoriza operarlos sobre desarrollo.

Comando acotado intentado de 9.3, con JAR ya construido por 9.2: `mvnw.cmd -B -Ppersistence-it '-Dit.test=ComposePersistenceIT' test-compile failsafe:integration-test failsafe:verify`. Terminó sin éxito por el digest. El guard de prueba demandflow.test.compose-file está preparado para exigir un archivo ausente sin fallback, pero su escenario negativo no se ejecutó tras el impedimento. La limpieza sí se comprobó: IDs Docker de contenedores/redes/volúmenes iguales al estado previo. No ejecutar pruebas contra D:/DOCKER_DATA/POSTGRES_DATA, ni restablecer/retagear imágenes o tocar el contenedor permanente para resolver esta divergencia.

### Enmienda autorizada de D2: índice oficial y alcance amd64 — 2026-11-30

Tras la inspección técnica independiente, el usuario autoriza conforme a ADR-008 reconocer `postgres@sha256:97fb53376be3e4fb1a8a61421daa69dcc3bf2fa39bda3259f5245f9a455af1a9`, exclusivamente para linux/amd64, como enmienda a D2 de setup-database. Se conserva como antecedente el índice evaluado `postgres@sha256:87c8b42f423b45d5247e6aa8fdb2e7762fec164c68a50fe3eb07e7bfcaf4dbcf`. Ambos índices oficiales referencian el mismo manifiesto amd64 `sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7`: la divergencia corresponde a la sustitución de riscv64 y su atestación, no al contenido amd64. La equivalencia se vuelve a contrastar mediante docker buildx imagetools inspect por tag y por ambos digests antes de aplicar el cambio; la imagen local conserva el índice autorizado y linux/amd64.

ComposePersistenceIT mantiene una comparación estricta del RepoDigests autorizado y exige linux/amd64 antes de crear contenedores. No confundir índice multiplataforma, manifiesto de plataforma, configuración e Image ID. No se cambia compose.yaml, PostgreSQL 17.12 Trixie ni la política general: cualquier digest futuro o arquitectura diferente requiere nueva revisión y autorización. Permanecen las condiciones de uso local y observaciones de seguridad; no se declara resolución de avisos ni aprobación para otras plataformas. Los documentos archivados `openspec/changes/archive/2026-11-25-setup-database/design.md` e `image-security-review.md` permanecen intactos. La autorización y los resultados efectivos de 9.3 se registran acumulativamente en `openspec/changes/manage-tariffs/evidence.md`; no constituyen un despliegue ni autorización de intervención sobre desarrollo.

Resultado de la reanudación de 9.3: el primer comando con el índice autorizado falla en sus dos casos por diferencias de representación de casts en CHECK después de pg_restore. El comparador de prueba se ajusta únicamente para normalizar los casts equivalentes de arrays literales varchar/text, conservando todos los valores, operadores y restricciones. Al repetir `mvnw.cmd -B -Ppersistence-it '-Dit.test=ComposePersistenceIT' test-compile failsafe:integration-test failsafe:verify`, el recorrido completo de la primera repetición pasa, incluidos recreación, respaldo/restauración y comparación de datos/versiones/eventos, propietarios/ACL/historial, índices y secuencias. La segunda repetición falla antes de restaurar, al inicializar su PostgreSQL destino: initdb no encuentra pg_commit_ts ni pg_logical/snapshots y termina con código 1. No se demuestra la causa de ese fallo ni se permite resolverlo mediante reinicio o intervención del almacenamiento permanente.

Por tanto, 9.3 permanece pendiente: no hay dos recorridos completos satisfactorios ni se ejecutó todavía el caso negativo deliberado de archivo Compose ausente. No repetir sin diagnóstico, ampliar tiempos o omitir aserciones para conseguir aprobación. El guard `demandflow.test.compose-file` sigue preparado solo para pruebas; su futura ejecución debe usar una ruta temporal previamente comprobada como inexistente y terminar Maven sin éxito con el mensaje explícito de prerrequisito, antes de secretos y Docker, sin fallback. Los proyectos temporales ejecutados se limpiaron y los IDs Docker volvieron a la baseline; JUnit no reportó errores de TempDir. Comandos, intentos fallidos y evidencias locales ignoradas quedan registrados en `openspec/changes/manage-tariffs/evidence.md`. Esta guía no autoriza desplegar sobre desarrollo ni continuar el grupo 10.

### Cierre técnico vigente de 9.3: vida de los bind mounts aislados — 2026-11-30

La continuación y corrección de infraestructura fueron expresamente autorizadas por el usuario. Cuatro diagnósticos offline de initdb (origen/destino en Temp de Windows y en target), con el mismo digest/amd64, sin red ni puertos, terminaron satisfactoriamente. No reprodujeron el ENOENT histórico ni demostraron que JUnit borrara carpetas durante initdb; no atribuir el incidente a un componente concreto sin evidencia. No se alteró Docker Desktop, sus contenedores permanentes ni configuración. La corrección hace explícita la propiedad/vida de los bind de prueba: raíz canónica exclusiva bajo target mediante TempDirFactory de JUnit, retención hasta el cierre de la clase, ejecución secuencial y PGDATA nuevo por UUID de proyecto; destino creado justo antes de usarlo. Finalmente se detienen/desmontan los proyectos propios antes de que JUnit elimine las carpetas; secretos y logs siguen aislados por repetición. No se sustituyen bind mounts por volúmenes ni se modifica compose.yaml o sus garantías.

Desde la raíz del repositorio, con Java 21, el JAR ya construido y Docker Linux disponible, el comando acotado `mvnw.cmd -B -Ppersistence-it '-Dit.test=ComposePersistenceIT' test-compile failsafe:integration-test failsafe:verify` ejecuta los dos recorridos independientes sobre PostgreSQL temporal. Resultado vigente: BUILD SUCCESS, dos pruebas, cero fallos/errores/omitidas. Comprueba recreación y respaldo/restauración del catálogo/auditoría, datos/versiones, historial, propietarios/ACL, restricciones/índices/secuencias y loopback con el índice/amd64 autorizados. No habilitar perfiles o rutas de desarrollo para este ensayo. La raíz de clase se registra sin rutas personales y debe desaparecer tras JUnit, también ante fallos.

Para el caso negativo, comprobar primero que `target/manage-tariffs-group9-3-prerequisite-absent.yaml` no existe y no crearlo. Invocar `mvnw.cmd -B -Ppersistence-it '-Dit.test=ComposePersistenceIT' '-Ddemandflow.test.compose-file=target/manage-tariffs-group9-3-prerequisite-absent.yaml' test-compile failsafe:integration-test failsafe:verify`. El resultado acreditado es BUILD FAILURE, código 1, dos fallos deliberados con `Isolated Compose prerequisite missing: compose file`, antes de secretos/Docker/JAR y sin fallback. No son pruebas positivas ni autorizan omisiones. Preservar los XML positivos antes del negativo: el último reporte ordinario refleja correctamente el fallo esperado; véase `openspec/changes/manage-tariffs/evidence.md` para logs/XML de ambos comandos, diagnóstico y observación de ciclo de vida.

La comparación de IDs Docker antes/después confirma limpieza de todos los recursos creados y conservación de los iniciales; no quedan raíces bind de prueba, y JUnit no reporta errores de limpieza de secretos/TempDir. 9.3 queda acreditada y el progreso es 31/33. La causa interna exacta del incidente histórico continúa sin demostrarse, aunque no reaparece con este aislamiento; no confundirlo con una certificación general de almacenamiento Windows. No ampliar esperas, repetir indiscriminadamente o debilitar restricciones ante nuevos errores. Esta verificación aislada no es despliegue permanente ni ejecución de las tareas del grupo 10; no modifica la política de revisión de imagen ni la enmienda limitada de D2.

### Verificación integrada y ejecución posterior del catálogo (grupo 10, 2026-11-30)

Con autorización ADR-008 del grupo 10 se ejecutaron `mvnw.cmd -B package` sin infraestructura (233 pruebas Surefire) y `mvnw.cmd -B -Ppersistence-it verify` exclusivamente con infraestructura temporal (233 Surefire y 61 Failsafe). Ambos finalizaron BUILD SUCCESS, sin fallos, errores ni omitidas. La matriz de 23 requisitos/71 escenarios, métodos concretos y resultados por clase se registra acumulativamente en `openspec/changes/manage-tariffs/evidence.md`. Esta comprobación integrada posterior complementa los registros históricos anteriores; no afirma que esos comandos se ejecutaran entonces ni cambia las instrucciones de aislamiento o la enmienda de digest limitada a linux/amd64.

El empaquetado no conecta a PostgreSQL. El perfil Maven persistence-it solicita integración aislada; no es el comando para arrancar sobre la BD permanente. Los reportes y logs quedan bajo target ignorado. Los dos proyectos Compose y sus destinos de restauración conservaron datos, auditoría, versiones, historial, ACL y almacenamiento de prueba; sus contenedores/redes/directorios se eliminaron, sin intervenir desarrollo. No se reaplicó ni editó V1–V3 en ningún entorno compartido.

**Instrucciones para una operación futura, todavía no ejecutada ni autorizada por estas pruebas:** obtener aprobación operativa independiente, identificar el proyecto y BD existentes, su puerto loopback, plataforma/digest aprobados y el directorio de secretos ya asociado al clúster. Detener escrituras y verificar un respaldo recuperable en destino aislado mediante el procedimiento de esta guía antes de aplicar versiones pendientes. No generar ni reemplazar secretos, reinicializar bootstrap, recrear el contenedor o modificar D:/DOCKER_DATA/POSTGRES_DATA para desplegar el catálogo.

Una vez autorizada esa operación y con el PostgreSQL existente disponible, usar Java 21 desde la raíz del repositorio. Sustituir ambos marcadores por los valores existentes comprobados (no contraseñas):

```powershell
$env:DEMANDFLOW_DB_PORT = '<puerto existente validado>'
$env:DEMANDFLOW_SECRETS_DIR = '<directorio padre existente de bootstrap y spring>'
java -jar target/demandflow-0.0.1-SNAPSHOT.jar --spring.profiles.active=persistence
```

El arranque explícito ejecuta las migraciones pendientes con demandflow_migrator y después valida las cuatro entidades con demandflow_app; requiere archivos externos spring/spring.flyway.password y spring/spring.datasource.password ya válidos, sin imprimirlos ni pasarlos como argumentos. El éxito exige historial V1/V2/V3 y checksums esperados, propietarios/permisos correctos, validación JPA y aplicación disponible solo en loopback. Navegar a http://127.0.0.1:8080/tariffs/periods y /tariffs/rates; si el puerto HTTP se cambia deliberadamente, usar el correspondiente sin ampliar server.address. La raíz / puede seguir respondiendo 404.

Ante fallo, detener el procedimiento y conservar el estado: V2 puede haber confirmado aunque V3 falle. No usar repair, baseline, clean, out-of-order, DDL Hibernate ni retorno silencioso a otro modo para ocultarlo. El arranque ordinario del mismo JAR sin el perfil conserva el modo sin BD, incluso con variables de conexión presentes. Mantener las observaciones de seguridad existentes y el límite sin autenticación/no exposición pública; este cierre de pruebas no es una nueva evaluación de vulnerabilidades ni autorización de despliegue.
