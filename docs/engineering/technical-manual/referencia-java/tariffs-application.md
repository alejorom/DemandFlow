# Servicios de tarifas

Paquete `io.github.alejorom.demandflow.tariffs.application`. Un proxy transaccional intercepta las llamadas desde el controlador. Las escrituras usan `READ_COMMITTED` y las consultas públicas indican `readOnly = true`. Las vistas se construyen dentro del servicio y salen de la transacción listas para Thymeleaf.

## TariffPeriodService

[TariffPeriodService](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/application/TariffPeriodService.java).

**Para empezar**. Editar un período implica más que cambiar tres valores. Este servicio reúne la búsqueda, las comprobaciones y el registro de auditoría para que se resuelvan como una sola operación.

+**Responsabilidad y dependencias**. Clase `@Service` que coordina vigencias y su auditoría. El constructor recibe `periods: TariffPeriodRepository` y `audit: CatalogAuditWriter`. Spring inyecta `entityManager: EntityManager` mediante `@PersistenceContext`. `@Transactional` aplica el límite de escritura.

**Métodos**. `create(String label, LocalDate startDate, LocalDate endDate)` valida, guarda y audita el alta. `list()` devuelve `List<PeriodView>` por ID y `get(Long id)` devuelve un `PeriodView`. `edit(Long id, Long expectedVersion, String label, LocalDate startDate, LocalDate endDate)` comprueba versión e intervalo y audita solo si hay cambio. `deactivate(Long id, Long expectedVersion)` y `reactivate(Long id, Long expectedVersion)` revalidan, cambian el estado y auditan. Los comandos devuelven `PeriodView`.

**Precondiciones y fallos**. Los IDs deben ser positivos y los cambios de existentes requieren versión coincidente. Fechas o IDs inválidos producen `IllegalArgumentException`, registros ausentes `EntityNotFoundException`, solapamientos o estados redundantes `CatalogConflictException`, y versiones ausentes u obsoletas `OptimisticLockingFailureException`. Los fallos de persistencia se propagan. `lock` obtiene bloqueo de fila, `checkOverlap` consulta antes de mutar, `snapshot` prepara datos de auditoría y `view` prepara el DTO.

**Código del repositorio**.

```java
boolean changed = period.edit(proposed.getLabel(), startDate, endDate);
if (changed) {
    entityManager.flush();
    audit.recordPeriod(id, Operation.UPDATE, before, snapshot(period), ActorOrigin.LOCAL_USER);
    entityManager.flush();
}
```

`period.edit(...)` devuelve `true` cuando cambia algún valor. La entidad ya está administrada por Hibernate y el primer `flush()` envía el cambio a la BD. Después se registra la auditoría y se sincroniza de nuevo. Los dos pasos siguen dentro de la transacción del servicio. La confirmación se realiza al salir por el proxy.

**Ejemplo y trazabilidad**. Con dos ediciones del mismo período, la segunda puede encontrar una versión obsoleta tras esperar el bloqueo. HU-001, RN-040/041, RF-CON-001/003/005, ADR-004/006, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md),.

**Escenario y prueba existente**. [Edición o cambio de estado obsoleto](../../../../openspec/specs/tariff-periods/spec.md#scenario-edición-o-cambio-de-estado-obsoleto). [CatalogStateConcurrencyIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogStateConcurrencyIT.java), `staleEditOrTransitionCannotOverwriteWinnerAfterWaitingForLock`. Verifica que una versión anterior no pisa el cambio que ganó el bloqueo.

### PeriodView

Record de salida con `id: Long`, `label: String`, dos fechas `LocalDate`, `active: boolean` y `version: Long`. El controlador lee sus accesores para mostrar datos y preparar el formulario.

## HourlyRateService

[HourlyRateService](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/application/HourlyRateService.java).

**Para empezar**. Cuando una tarifa cambia de importe, conserva su identidad y sus referencias. Este servicio decide el orden de lectura y escritura para que una corrección y un cambio de período puedan convivir de forma coherente.

+**Responsabilidad y dependencias**. Clase `@Service` y `@Transactional` que coordina tarifas. El constructor recibe `rates: HourlyRateRepository`, `periods: TariffPeriodRepository`, `types: RequirementTypeRepository` y `audit: CatalogAuditWriter`. `@PersistenceContext` inyecta `entityManager: EntityManager`.

**Métodos**. `create(Long periodId, Short typeId, BigDecimal amountCop)` exige período activo, tipo fijo existente y par libre. `list()` devuelve `List<RateView>`, `listTypes()` devuelve `List<TypeView>` y `get(Long id)` devuelve `RateView`. `correctAmount(Long id, Long expectedVersion, BigDecimal amountCop)` cambia el valor si es diferente. `deactivate(Long id, Long expectedVersion)` y `reactivate(Long id, Long expectedVersion)` cambian el estado. Reactivar exige período activo. Todos los comandos devuelven `RateView`.

**Precondiciones y fallos**. IDs positivos, importe exacto y versión coincidente cuando la tarifa ya existe. `IllegalArgumentException` señala parámetros inválidos, `EntityNotFoundException` referencias ausentes, `OptimisticLockingFailureException` versión ausente u obsoleta y `CatalogConflictException` duplicado, período inactivo o estado redundante. Los fallos de persistencia se propagan. `lock` obtiene el ID del período, lo bloquea y carga la tarifa. `writeAudit` sincroniza la escritura, anexa diferencias y sincroniza eventos. `read` convierte la proyección.

**Ejemplo y trazabilidad**. Una tarifa activa de un período inactivo admite corregir el importe y conserva su indisponibilidad. HU-002, RN-026/027/028, RF-TAR-001/003, ADR-004/006, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), [CatalogApplicationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogApplicationIT.java), `correctionsPreserveIdentityAssociationsAndAllStateCombinationsWhileTransitionsStayExplicit`, y [CatalogCommandTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogCommandTests.java), `rateCommandsProjectThenLockThenLoadAndFlushBusinessBeforeAudit`.

**Escenario y prueba existente**. [Corrección bajo período inactivo](../../../../openspec/specs/hourly-rates/spec.md#scenario-corrección-bajo-período-inactivo). [CatalogApplicationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogApplicationIT.java), `correctionsPreserveIdentityAssociationsAndAllStateCombinationsWhileTransitionsStayExplicit`. Acredita la corrección en distintas combinaciones de estado y la conservación de las referencias.

### TypeView

Record para opciones. Expone `id: Short`, `code: String` y `name: String`, provenientes de los tipos fijos.

### RateView

Record de listado y detalle. Expone `id` y `periodId` como `Long`, `periodLabel` y `typeName` como `String`, `typeId: Short`, `amountCop: BigDecimal`, los booleanos `active`, `periodActive`, `available`, y `version: Long`. Su constructor recibe la proyección y sus accesores permiten renderizar sin cargar entidades.

## CatalogFailureTranslator

[CatalogFailureTranslator](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/application/CatalogFailureTranslator.java).

**Para empezar**. El servicio puede detectar una regla incumplida o recibir un error de la BD. Después de terminar la transacción, este traductor ayuda al controlador a presentar el motivo con un mensaje comprensible.

+**Responsabilidad**. Clase `@Component` que transforma excepciones de catálogo en mensajes controlados. Depende de metadatos de Spring, Hibernate y PostgreSQL. Su constante `AUDIT_INSERT: Pattern` reconoce el destino del INSERT de auditoría.

**Método**. `translate(Throwable failure)` devuelve `Failure`. Examina causas y excepciones SQL encadenadas mediante `causes`, usando identidad para evitar ciclos. Considera contención, contexto de auditoría, versiones, SQLSTATE con nombre estructurado de restricción y conflictos de dominio. `result` selecciona mensajes fijos. Devuelve `UNEXPECTED` si falta una coincidencia y lanza `IllegalStateException` si la transacción sigue abierta.

**Ejemplo y trazabilidad**. La exclusión GiST solo se interpreta como solapamiento si coinciden estado y restricción conocidos. RF-CON-005, ADR-004/007, [CatalogFailureTranslatorTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogFailureTranslatorTests.java), `sqlStateAndStructuredConstraintMustMatchWithoutInspectingMessages`, y [CatalogFailureTranslationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogFailureTranslationIT.java).

**Escenario y prueba existente**. [Fallo al guardar auditoría](../../../../openspec/specs/catalog-audit/spec.md#scenario-fallo-al-guardar-auditoría). [CatalogFailureTranslationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogFailureTranslationIT.java), `realConstraintsBusinessRulesAndAuditFailuresAreDistinctAndSafeAfterRollback`. Contrasta conflictos reales, clasificación del fallo de auditoría y mensajes seguros tras el rollback.

### Code

Enum de resultados. Incluye conflictos de dominio y versión, contención, validación, ausencia, referencia, auditoría y fallo inesperado.

### Failure

Record con `code: Code` y `message: String`. El controlador interpreta el código para elegir el estado HTTP.
