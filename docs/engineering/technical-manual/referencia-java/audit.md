# Auditoría Java

Paquetes `io.github.alejorom.demandflow.audit.application` e `io.github.alejorom.demandflow.audit.persistence`. Véase el [recorrido de auditoría](../modulos/audit.md).

## CatalogAuditWriter

[CatalogAuditWriter](../../../../src/main/java/io/github/alejorom/demandflow/audit/application/CatalogAuditWriter.java). **Responsabilidad y dependencias**. Clase `@Service` llamada por los servicios de catálogo. Su constructor inyecta `insert: CatalogAuditInsert` y `clock: Clock`. `@Transactional(propagation = MANDATORY)` exige una transacción activa.

**Métodos**. `recordPeriod(Long id, Operation operation, PeriodState before, PeriodState after, ActorOrigin origin)` y `recordRate(Long id, Operation operation, RateState before, RateState after, ActorOrigin origin)` devuelven `void`. Requieren ID, operación, estado posterior y origen presentes. El estado anterior se omite solo en alta. `fields` serializa estados y `append` selecciona diferencias e inserta filas. Produce `IllegalArgumentException` ante descripciones incoherentes o reasignación. Una referencia obligatoria ausente puede producir `NullPointerException` y un importe interno no representable exactamente con dos decimales, `ArithmeticException`. Sin transacción activa el proxy rechaza la llamada.

**Ejemplo y trazabilidad**. Dos campos modificados comparten UUID e instante. Estados iguales en edición producen cero filas. HU-001/002, RN-018/019/020/028, ADR-006, [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md), y [AuditWriterTests](../../../../src/test/java/io/github/alejorom/demandflow/AuditWriterTests.java), `periodEditRecordsOnlyRealDifferencesIncludingIsoDates`.

### Operation

Enum `CREATE`, `UPDATE`, `DEACTIVATE` y `REACTIVATE`. Se usa para validar el tipo de diferencia.

### ActorOrigin

Enum `LOCAL_USER` o `SYSTEM`. El llamador elige el origen del servidor.

### PeriodState

Record con `label: String`, `startDate: LocalDate`, `endDate: LocalDate` y `active: boolean`. Representa los campos permitidos de una vigencia.

### RateState

Record con `periodId: Long`, `typeId: Short`, `amountCop: BigDecimal` y `active: boolean`. Permite representar un alta y comprobar la conservación de las referencias en cambios posteriores.

## CatalogAuditInsert

[CatalogAuditInsert](../../../../src/main/java/io/github/alejorom/demandflow/audit/persistence/CatalogAuditInsert.java). **Responsabilidad y atributos**. Clase `@Repository` con `entityManager: EntityManager` por `@PersistenceContext`. Provee un único punto de inserción.

**Método y ejemplo**. `append(CatalogAuditEvent event)` requiere evento válido y transacción activa por `@Transactional(propagation = MANDATORY)`. Devuelve `void` y llama a `persist`. Los fallos al escribir se propagan. Una inserción rechazada afecta a la transacción que abrió el servicio.

**Trazabilidad**. HU-001/002, RN-028, RF-CON-003/005, ADR-004/006, [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md) y [CatalogAuditWriterIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogAuditWriterIT.java), `callerTransactionRollsBackBusinessAndEveryAuditRowOnInitialIntermediateBusinessAndCommitFailures`.

## CatalogAuditEvent

[CatalogAuditEvent](../../../../src/main/java/io/github/alejorom/demandflow/audit/persistence/CatalogAuditEvent.java). **Responsabilidad**. Clase de entidad para una fila de auditoría. `@Entity`, `@Table` y `@Immutable` mapean `demandflow.catalog_audit_event` como entidad inmutable en Hibernate.

**Atributos**. `id: Long` usa `@Id` con identidad. `mutationId: UUID` agrupa filas. `periodId` y `rateId` son `Long` opcionales por separado y exclusivos en el esquema. `entityType`, `operation`, `field`, `beforeValue`, `afterValue` y `actorOrigin` son `String`. `beforeValue` puede faltar en un alta. `occurredAt: Instant` mapea precisión de microsegundos. Las columnas de negocio son no actualizables.

**Constructor, métodos y ejemplo**. El constructor protegido sin argumentos sirve a JPA. El constructor público recibe los diez atributos distintos del ID generado y los asigna. Los accesores devuelven cada campo. Un evento de período usa `periodId` presente y `rateId` nulo. La BD comprueba la integridad al persistir.

**Trazabilidad**. HU-001/002, RN-018/019/028, ADR-006, [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md) y [CatalogAuditSchemaIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogAuditSchemaIT.java), `auditChecksRejectInvalidReferencesFieldsNoChangesAndDuplicateMutationFields`.
