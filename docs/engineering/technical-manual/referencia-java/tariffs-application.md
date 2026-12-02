# Servicios de tarifas

Paquete `io.github.alejorom.demandflow.tariffs.application`. Un proxy transaccional intercepta las llamadas desde el controlador. Las escrituras usan `READ_COMMITTED` y las consultas públicas indican `readOnly = true`. Las vistas se construyen dentro del servicio y salen de la transacción listas para Thymeleaf.

## TariffPeriodService

[TariffPeriodService](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/application/TariffPeriodService.java). **Responsabilidad y dependencias**. Clase `@Service` que coordina vigencias y su auditoría. El constructor recibe `periods: TariffPeriodRepository` y `audit: CatalogAuditWriter`. Spring inyecta `entityManager: EntityManager` mediante `@PersistenceContext`. `@Transactional` aplica el límite de escritura.

**Métodos**. `create(String label, LocalDate startDate, LocalDate endDate)` valida, guarda y audita el alta. `list()` devuelve `List<PeriodView>` por ID y `get(Long id)` devuelve un `PeriodView`. `edit(Long id, Long expectedVersion, String label, LocalDate startDate, LocalDate endDate)` comprueba versión e intervalo y audita solo si hay cambio. `deactivate(Long id, Long expectedVersion)` y `reactivate(Long id, Long expectedVersion)` revalidan, cambian el estado y auditan. Los comandos devuelven `PeriodView`.

**Precondiciones y fallos**. Los IDs deben ser positivos y los cambios de existentes requieren versión coincidente. Fechas o IDs inválidos producen `IllegalArgumentException`, registros ausentes `EntityNotFoundException`, solapamientos o estados redundantes `CatalogConflictException`, y versiones ausentes u obsoletas `OptimisticLockingFailureException`. Los fallos de persistencia se propagan. `lock` obtiene bloqueo de fila, `checkOverlap` consulta antes de mutar, `snapshot` prepara datos de auditoría y `view` prepara el DTO.

**Ejemplo y trazabilidad**. Con dos ediciones del mismo período, la segunda puede encontrar una versión obsoleta tras esperar el bloqueo. HU-001, RN-040/041, RF-CON-001/003/005, ADR-004/006, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), y [CatalogStateConcurrencyIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogStateConcurrencyIT.java), `staleEditOrTransitionCannotOverwriteWinnerAfterWaitingForLock`.

### PeriodView

Record de salida con `id: Long`, `label: String`, dos fechas `LocalDate`, `active: boolean` y `version: Long`. El controlador lee sus accesores para mostrar datos y preparar el formulario.

## HourlyRateService

[HourlyRateService](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/application/HourlyRateService.java). **Responsabilidad y dependencias**. Clase `@Service` y `@Transactional` que coordina tarifas. El constructor recibe `rates: HourlyRateRepository`, `periods: TariffPeriodRepository`, `types: RequirementTypeRepository` y `audit: CatalogAuditWriter`. `@PersistenceContext` inyecta `entityManager: EntityManager`.

**Métodos**. `create(Long periodId, Short typeId, BigDecimal amountCop)` exige período activo, tipo fijo existente y par libre. `list()` devuelve `List<RateView>`, `listTypes()` devuelve `List<TypeView>` y `get(Long id)` devuelve `RateView`. `correctAmount(Long id, Long expectedVersion, BigDecimal amountCop)` cambia el valor si es diferente. `deactivate(Long id, Long expectedVersion)` y `reactivate(Long id, Long expectedVersion)` cambian el estado. Reactivar exige período activo. Todos los comandos devuelven `RateView`.

**Precondiciones y fallos**. IDs positivos, importe exacto y versión coincidente cuando la tarifa ya existe. `IllegalArgumentException` señala parámetros inválidos, `EntityNotFoundException` referencias ausentes, `OptimisticLockingFailureException` versión ausente u obsoleta y `CatalogConflictException` duplicado, período inactivo o estado redundante. Los fallos de persistencia se propagan. `lock` obtiene el ID del período, lo bloquea y carga la tarifa. `writeAudit` sincroniza la escritura, anexa diferencias y sincroniza eventos. `read` convierte la proyección.

**Ejemplo y trazabilidad**. Una tarifa activa de un período inactivo admite corregir el importe y conserva su indisponibilidad. HU-002, RN-026/027/028, RF-TAR-001/003, ADR-004/006, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), [CatalogApplicationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogApplicationIT.java), `correctionsPreserveIdentityAssociationsAndAllStateCombinationsWhileTransitionsStayExplicit`, y [CatalogCommandTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogCommandTests.java), `rateCommandsProjectThenLockThenLoadAndFlushBusinessBeforeAudit`.

### TypeView

Record para opciones. Expone `id: Short`, `code: String` y `name: String`, provenientes de los tipos fijos.

### RateView

Record de listado y detalle. Expone `id` y `periodId` como `Long`, `periodLabel` y `typeName` como `String`, `typeId: Short`, `amountCop: BigDecimal`, los booleanos `active`, `periodActive`, `available`, y `version: Long`. Su constructor recibe la proyección y sus accesores permiten renderizar sin cargar entidades.

## CatalogFailureTranslator

[CatalogFailureTranslator](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/application/CatalogFailureTranslator.java). **Responsabilidad**. Clase `@Component` que transforma excepciones de catálogo en mensajes controlados. Depende de metadatos de Spring, Hibernate y PostgreSQL. Su constante `AUDIT_INSERT: Pattern` reconoce el destino del INSERT de auditoría.

**Método**. `translate(Throwable failure)` devuelve `Failure`. Examina causas y excepciones SQL encadenadas mediante `causes`, usando identidad para evitar ciclos. Considera contención, contexto de auditoría, versiones, SQLSTATE con nombre estructurado de restricción y conflictos de dominio. `result` selecciona mensajes fijos. Devuelve `UNEXPECTED` si falta una coincidencia y lanza `IllegalStateException` si la transacción sigue abierta.

**Ejemplo y trazabilidad**. La exclusión GiST solo se interpreta como solapamiento si coinciden estado y restricción conocidos. RF-CON-005, ADR-004/007, [CatalogFailureTranslatorTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogFailureTranslatorTests.java), `sqlStateAndStructuredConstraintMustMatchWithoutInspectingMessages`, y [CatalogFailureTranslationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogFailureTranslationIT.java).

### Code

Enum de resultados. Incluye conflictos de dominio y versión, contención, validación, ausencia, referencia, auditoría y fallo inesperado.

### Failure

Record con `code: Code` y `message: String`. El controlador interpreta el código para elegir el estado HTTP.
