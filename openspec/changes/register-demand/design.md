# Design

## Context

El catálogo de `main` contiene `TariffPeriod`, `RequirementType` y `HourlyRate`. V1–V3 en `src/main/resources/db/migration/` crean el esquema, el catálogo con exclusión GiST inclusiva y unicidad por combinación, y la auditoría de catálogo restringida a tarifas y períodos. `HourlyRateRepository.readCatalog` proyecta disponibilidad informativa. Las mutaciones de tarifas y períodos usan `READ_COMMITTED` y `TariffPeriodRepository.findByIdForUpdate` en `src/main/java/io/github/alejorom/demandflow/tariffs/`. `CatalogAuditWriter` requiere una transacción existente y usa un reloj UTC. Aún no hay persistencia ni comprobación de demandas vinculadas.

Las pruebas `CatalogStateConcurrencyIT`, `CatalogUniquenessConcurrencyIT`, `CatalogCommandAtomicityIT`, `CatalogAuditSchemaIT` y `MigrationEvolutionIT` en `src/test/java/io/github/alejorom/demandflow/` aportan patrones para carreras, permisos, rollback y evolución. Esas pruebas cubren el catálogo y la infraestructura vigentes. Los nuevos contratos están en [registro](specs/demand-registration/spec.md) y [vigencias](specs/tariff-periods/spec.md).

## Goals / Non-Goals

**Objetivos.** Incorporar el módulo `demands` en el monolito modular, establecer su integridad referencial y económica, y reutilizar la coordinación transaccional del catálogo y el perfil persistente.

**Límites.** El contrato HTTP se limita al formulario y su confirmación. Se excluyen las mutaciones posteriores y las superficies de consulta de [la propuesta](proposal.md). La infraestructura continúa en el entorno local protegido.

## Decisions

### D1. Identidad y modelo persistente

`Demand` conserva `id`, `jiraKey` normalizada, `typeId`, `periodId`, `rateId`, `estimatedHours`, `contractedHours`, `appliedHourlyRateCop`, `totalCop`, `active` inicial verdadero y `createdAt` en UTC. El proyecto se obtiene del prefijo. El modelo mantiene la clave inmutable desde el alta y prepara el campo `version` para la futura concurrencia optimista aprobada en RF-CON-001, sin agregar comandos de edición.

Validar la clave normalizada con mayúsculas independientes de la configuración regional y con sufijo textual que contenga un dígito no cero. El sufijo de hasta el tamaño permitido se trata como texto para conservar ceros y evitar desbordamientos. Consultar unicidad global antes del insert. Usar `VARCHAR(50) NOT NULL` y restricción global `UNIQUE` con nombre estable sobre la clave canónica, con comprobación de formato y de sufijo positivo en PostgreSQL. Traducir la restricción concreta de unicidad a duplicado funcional, incluida la colisión a la confirmación.

Usar una FK compuesta desde demanda a `hourly_rate(id, period_id, type_id)` respaldada por una clave única adicional de referencia. Las FK del catálogo aseguran la existencia de tipo y vigencia transitivamente. Indexar `demand.period_id` para verificar vigencias usadas sin filtrar por estado. El conjunto evita referencias cruzadas a otra combinación; guardar solo el ID de tarifa se evaluó y obligaría a derivar dos referencias explícitas del modelo cada vez. Aplican `docs/architecture/data-model.md`, `docs/architecture-decisions/ADR-001-architectural-style.md` y `docs/architecture-decisions/ADR-004-jpa-flyway.md`. Cubre DR-02/03/06.

### D2. Resolución del catálogo y protección de fechas

El formulario puede presentar una lectura informativa de los tipos fijos y de las combinaciones disponibles. La vigencia se elige explícitamente. RN-011 y RF-TAR-003 determinan la selección por combinación y estado activo de ambas filas. RF-PER-004 y RF-CON-004 gobiernan los intervalos del catálogo. El alta carece de fecha de referencia para filtrar por calendario.

En una transacción `READ_COMMITTED`, tras validar entradas y consultar unicidad, adquirir primero el bloqueo de escritura de la vigencia con el mecanismo de `findByIdForUpdate`. Leer después la tarifa de la combinación en una consulta nueva y mantener el bloqueo hasta confirmar. Todas las escrituras actuales de tarifa y vigencia siguen ese mismo bloqueo de vigencia: una lectura posterior lo aprovecha para observar el valor y estado actual. Evitar usar entidades precargadas desde la vista como fuente de decisión. El orden período → tarifa que ya usa el catálogo serializa correcciones, cambios de estado y altas de tarifa en esa vigencia. Un bloqueo adicional de tarifa sería redundante bajo este protocolo de escritura.

En el comando existente de períodos, con el mismo bloqueo y la versión comprobada, consultar si hay cualquier fila de demanda vinculada antes de modificar fechas. Las ediciones de etiqueta y transiciones válidas de estado siguen sus reglas vigentes. La garantía cubre los casos de uso de la aplicación y se verifica con ambas secuencias de confirmación. Un control solo al abrir el formulario dejaría una ventana de carrera. Aplican RF-PER-001/002, RF-TAR-003/004, RF-CON-002/004/005 y `openspec/changes/archive/2026-12-01-manage-tariffs/design.md` (D2). Cubre DR-04/06 y el delta de períodos.

### D3. Cálculo y snapshot

Representar horas, tarifa e importe con `BigDecimal`. Validar escala y rango sobre los datos originales antes del mapeo al almacenamiento. PostgreSQL puede redondear al convertir al tipo `NUMERIC(p,s)`, por lo que esa conversión no sirve para validar entradas. Persistir horas `NUMERIC(12,2)`, snapshot `NUMERIC(15,2)` e importe `NUMERIC(27,2)`, con restricciones de nulidad, signo y límites que también excluyan valores especiales. Copiar el valor de la tarifa resuelta al snapshot y usarlo para multiplicar las horas contratadas; aplicar `setScale(2, HALF_UP)` al producto. Se evaluó calcular al leer desde el catálogo y se descartó porque el valor de origen es mutable. Aplican RF-MON-001..005 y `docs/architecture-decisions/ADR-006-audit-history.md`. Cubre DR-01/05/06.

### D4. Alta y auditoría en una transacción

El servicio de aplicación valida, resuelve el catálogo bajo bloqueo, inserta la demanda, obtiene su ID, agrega el evento mediante un escritor de auditoría con propagación obligatoria y confirma ambos registros. Las excepciones se traducen fuera del límite transaccional para cubrir fallos de escritura, vaciado y confirmación sin éxito prematuro. Distinguir clave duplicada, catálogo no elegible, conflicto reintentable y fallo inesperado mediante mensajes seguros. Reutilizar el reloj UTC y el patrón de auditoría del catálogo. Modelar físicamente `demand_audit_event` con ID, FK a demanda, entidad `DEMAND`, operación `CREATE`, instante con zona, origen `LOCAL_USER` y estado posterior JSONB de campos explícitos (clave, referencias, horas, snapshot, importe y estado). La representación de esta operación expresa un estado anterior ausente. Aplicar permiso de inserción y lectura para la operación y su verificación, sin permisos de actualización, borrado ni truncado para el rol de aplicación. No incluir datos arbitrarios del formulario ni información de identidad.

Extender la tabla de catálogo se evaluó y requeriría alterar sus restricciones de forma y su contrato histórico por campo. Un evento por alta permite cotejar la fila y su contenido sin reestructurar datos V3. La auditoría por el flujo de aplicación no promete cobertura de escrituras administrativas externas. Aplican `docs/architecture-decisions/ADR-006-audit-history.md`, `openspec/specs/catalog-audit/spec.md` y RF-CON-003/005. Cubre DR-03/07.

### D5. Entrada web y perfil

Proponer `GET /demands/new` y `POST /demands` con un DTO de cinco campos y confirmación vía Post/Redirect/Get al formulario, con mensaje temporal después del commit. El catálogo mostrado se carga en servidor, con vigencias activas y combinaciones elegibles, y el formulario funciona sin JavaScript. Validar selecciones y decimales en servidor, aplicar escape y reutilizar CSRF, CSP y tratamiento seguro de errores del proyecto. Una SPA introduciría otra superficie de despliegue sin resolver la necesidad. Incluir `demands` en la configuración de escaneo de componentes, entidades y repositorios del perfil `persistence`, así como en el filtro del escaneo general presente en `DemandFlowApplication`. Aplican `docs/architecture-decisions/ADR-002-java-spring.md`, `docs/architecture-decisions/ADR-005-server-rendered-ui.md`, `docs/architecture-decisions/ADR-007-security-baseline.md`, `docs/engineering/security-standards.md` y `openspec/specs/application-startup/spec.md`. Cubre DR-01/04/08.

## Risks / Trade-offs

- Contención por vigencia → mantener la transacción corta y probar ambos órdenes de confirmación y el resultado seguro de conflictos. Las altas en vigencias distintas permiten comprobar el `UNIQUE` JIRA sin depender de ese bloqueo.
- Drift entre aplicación y esquema → probar formato y clave reservada, FK de combinación, escala de entrada en el servidor y límites de almacenamiento en PostgreSQL real.
- Atomicidad aparente → verificar los dos registros desde otra conexión e inducir fallos en escritura de negocio, auditoría y commit. Probar que se confirma un solo evento ante reenvío duplicado.
- Contratos de catálogo con texto histórico sobre obligaciones diferidas → el delta introduce el requisito verificable de fechas protegidas. Registrar las remisiones históricas al revisar la coherencia documental conforme a ADR-008.
- Pruebas de migración acopladas a V1–V3 → `MigrationEvolutionIT` fija esas versiones y usa fixtures V4. Mantener casos históricos aislados de la nueva migración y evitar compartir versión en un conjunto de ubicaciones Flyway.

## Migration Plan

Tras la aprobación expresa, agregar una migración productiva posterior a V3 para tablas, claves, índices y permisos mínimos de demanda y su auditoría. Preservar V1–V3 y comprobar arranque predeterminado sin BD, creación desde cero, evolución desde V3 con catálogo y eventos existentes, segunda ejecución sin cambios y fallo de migración en una base aislada. Hibernate valida y Flyway administra el esquema. Usar los roles del entorno local conforme a `docs/architecture-decisions/ADR-003-postgresql-docker.md`, `docs/engineering/local-persistence-guide.md` y `openspec/specs/local-persistence/spec.md`.

Si falla el despliegue, verificar el estado de Flyway y el rollback transaccional sobre la revisión correspondiente. Tras confirmar altas, la recuperación preserva demanda y auditoría. Un binario anterior que permite editar fechas sin consultar demandas requiere retirar ese acceso y decidir la recuperación con revisión humana. La estrategia de verificación se rige por `docs/engineering/testing-strategy.md` y `docs/architecture-decisions/ADR-008-openspec-agents.md`.
