# Auditoría Java

Paquetes `io.github.alejorom.demandflow.audit.application` e `io.github.alejorom.demandflow.audit.persistence`. Véase el [recorrido de auditoría](../modulos/audit.md).

## CatalogAuditWriter

[CatalogAuditWriter](../../../../src/main/java/io/github/alejorom/demandflow/audit/application/CatalogAuditWriter.java).

**Para empezar**. Si una edición cambia dos campos, el escritor compara lo que había antes y después y registra una fila por cada diferencia. Ambas filas pueden localizarse juntas por el mismo identificador de mutación.

+**Responsabilidad y dependencias**. Clase `@Service` llamada por los servicios de catálogo. Su constructor inyecta `insert: CatalogAuditInsert` y `clock: Clock`. `@Transactional(propagation = MANDATORY)` exige una transacción activa.

**Métodos**. `recordPeriod(Long id, Operation operation, PeriodState before, PeriodState after, ActorOrigin origin)` y `recordRate(Long id, Operation operation, RateState before, RateState after, ActorOrigin origin)` devuelven `void`. Requieren ID, operación, estado posterior y origen presentes. El estado anterior se omite solo en alta. `fields` serializa estados y `append` selecciona diferencias e inserta filas. Produce `IllegalArgumentException` ante descripciones incoherentes o reasignación. Una referencia obligatoria ausente puede producir `NullPointerException` y un importe interno no representable exactamente con dos decimales, `ArithmeticException`. Sin transacción activa el proxy rechaza la llamada.

**Ejemplo y trazabilidad**. Dos campos modificados comparten UUID e instante. Estados iguales en edición producen cero filas. HU-001/002, RN-018/019/020/028, ADR-006, [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md),.

**Escenario y prueba existente**. [Edición de etiqueta o fechas permitidas](../../../../openspec/specs/catalog-audit/spec.md#scenario-edición-de-etiqueta-o-fechas-permitidas). [AuditWriterTests](../../../../src/test/java/io/github/alejorom/demandflow/AuditWriterTests.java), `periodEditRecordsOnlyRealDifferencesIncludingIsoDates`. Comprueba las diferencias efectivas de etiqueta y fecha en el escritor.

### Operation

Enum `CREATE`, `UPDATE`, `DEACTIVATE` y `REACTIVATE`. Se usa para validar el tipo de diferencia.

### ActorOrigin

Enum `LOCAL_USER` o `SYSTEM`. El llamador elige el origen del servidor.

### PeriodState

Record con `label: String`, `startDate: LocalDate`, `endDate: LocalDate` y `active: boolean`. Representa los campos permitidos de una vigencia.

### RateState

Record con `periodId: Long`, `typeId: Short`, `amountCop: BigDecimal` y `active: boolean`. Permite representar un alta y comprobar la conservación de las referencias en cambios posteriores.

## CatalogAuditInsert

[CatalogAuditInsert](../../../../src/main/java/io/github/alejorom/demandflow/audit/persistence/CatalogAuditInsert.java).

**Para empezar**. El escritor prepara qué ocurrió. Esta clase entrega el evento a JPA dentro de la transacción que abrió el servicio. Si esa transacción se revierte, la fila de auditoría tampoco queda guardada.

+**Responsabilidad y atributos**. Clase `@Repository` con `entityManager: EntityManager` por `@PersistenceContext`. Provee un único punto de inserción.

**Método y ejemplo**. `append(CatalogAuditEvent event)` requiere evento válido y transacción activa por `@Transactional(propagation = MANDATORY)`. Devuelve `void` y llama a `persist`. Los fallos al escribir se propagan. Una inserción rechazada afecta a la transacción que abrió el servicio.

**Código del repositorio**.

```java
@Transactional(propagation = Propagation.MANDATORY)
public void append(CatalogAuditEvent event) {
    entityManager.persist(event);
}
```

`MANDATORY` exige una transacción abierta por el llamador. `persist` incorpora el evento al contexto JPA para guardarlo dentro de esa transacción. Por ejemplo, si se revierte la corrección del importe, el evento de esa corrección también se revierte.

**Trazabilidad**. HU-001/002, RN-028, RF-CON-003/005, ADR-004/006, [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md).

**Escenario y prueba existente**. [Fallo de mutación o confirmación](../../../../openspec/specs/catalog-audit/spec.md#scenario-fallo-de-mutación-o-confirmación). [CatalogAuditWriterIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogAuditWriterIT.java), `callerTransactionRollsBackBusinessAndEveryAuditRowOnInitialIntermediateBusinessAndCommitFailures`. Comprueba el rollback del negocio y los eventos, incluso al fallar la confirmación.

## CatalogAuditEvent

[CatalogAuditEvent](../../../../src/main/java/io/github/alejorom/demandflow/audit/persistence/CatalogAuditEvent.java).

**Para empezar**. Cada instancia representa una fila de historial para un campo. Guarda el valor anterior y el nuevo, junto con el dato que permite identificar el período o la tarifa.

+**Responsabilidad**. Clase de entidad para una fila de auditoría. `@Entity`, `@Table` y `@Immutable` mapean `demandflow.catalog_audit_event` como entidad inmutable en Hibernate.

**Atributos**. `id: Long` usa `@Id` con identidad. `mutationId: UUID` agrupa filas. `periodId` y `rateId` son `Long` opcionales por separado y exclusivos en el esquema. `entityType`, `operation`, `field`, `beforeValue`, `afterValue` y `actorOrigin` son `String`. `beforeValue` puede faltar en un alta. `occurredAt: Instant` mapea precisión de microsegundos. Las columnas de negocio son no actualizables.

**Constructor, métodos y ejemplo**. El constructor protegido sin argumentos sirve a JPA. El constructor público recibe los diez atributos distintos del ID generado y los asigna. Los accesores devuelven cada campo. Un evento de período usa `periodId` presente y `rateId` nulo. La BD comprueba la integridad al persistir.

**Trazabilidad**. HU-001/002, RN-018/019/028, ADR-006, [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md) y [CatalogAuditSchemaIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogAuditSchemaIT.java), `auditChecksRejectInvalidReferencesFieldsNoChangesAndDuplicateMutationFields`.

**Escenario y prueba existente**. [Intento de alterar el historial desde la aplicación](../../../../openspec/specs/catalog-audit/spec.md#scenario-intento-de-alterar-el-historial-desde-la-aplicación). [CatalogAuditSchemaIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogAuditSchemaIT.java), `runtimeCanWriteOnlyApprovedColumnsAndCannotAlterHistoryOrFixedTypes`. Comprueba los permisos de solo adición del rol de aplicación.
