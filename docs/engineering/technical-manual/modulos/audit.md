# Módulo audit

Cada cambio efectivo del catálogo queda representado por filas de `demandflow.catalog_audit_event`. Una edición que modifica la etiqueta y la fecha final de un período produce dos filas con el mismo `mutation_id`, instante y operación. Cada fila identifica el campo y registra sus valores anterior y posterior. En un alta, el valor anterior está ausente.

## Cómo se produce un evento

1. El servicio prepara un `PeriodState` o `RateState` con valores del dominio. En una edición puede comparar el estado previo con el posterior. Estos son datos internos distintos del snapshot tarifario de una demanda, que pertenece a un incremento pendiente.
2. `CatalogAuditWriter` transforma estados en campos permitidos, selecciona diferencias, obtiene un UUID y lee el `Clock` una vez para la mutación. La precisión se trunca a microsegundos para el almacenamiento. Los servicios del catálogo pasan `LOCAL_USER`. El escritor admite también `SYSTEM`.
3. `CatalogAuditInsert` recibe un `CatalogAuditEvent` por diferencia y lo hace persistente con `EntityManager`. `Propagation.MANDATORY` exige que el llamador ya haya abierto una transacción.
4. El servicio hace `flush` y el proxy confirma la mutación con sus eventos. Un error al persistir auditoría, al guardar catálogo o al confirmar puede revertir el conjunto. El controlador solo redirige si la llamada retorna con éxito.

## Cómo comprobar el rollback

`CatalogCommandAtomicityIT` provoca fallos de negocio, de auditoría y al confirmar en un entorno aislado. Comprueba el estado posterior y que el comando carezca de resultado de éxito prematuro. `CatalogAuditWriterIT` cubre metadatos, preservación de eventos de operaciones sucesivas, permisos y rollback del llamador. Los casos documentados en [pruebas y trazabilidad](../pruebas-y-trazabilidad.md) permiten seguir el contraste.

El módulo escribe auditoría del catálogo. La consulta visual de historial de HU-006 queda pendiente. Las [fichas Java de audit](../referencia-java/audit.md), el [esquema físico](../persistencia.md#relaciones-físicas), [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md) y [ADR-006](../../../architecture-decisions/ADR-006-audit-history.md) proporcionan los detalles técnicos y de diseño.
