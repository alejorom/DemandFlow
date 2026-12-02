# Persistencia

Con `persistence`, Flyway y la aplicación se conectan con roles distintos. El bootstrap de Compose prepara roles e `infra` en la inicialización de PostgreSQL. Flyway utiliza `demandflow_migrator` y `infra.flyway_schema_history`. La aplicación utiliza `demandflow_app` para operar el catálogo y anexar auditoría. La [guía de persistencia local](../local-persistence-guide.md) contiene los procedimientos de entorno, migración y recuperación.

## De una entidad a PostgreSQL

JPA define el contrato de mapeo. Hibernate lo implementa. Por ejemplo, `@Entity` y `@Table` vinculan `HourlyRate` con `demandflow.hourly_rate`. `@ManyToOne` representa las referencias Java a `TariffPeriod` y `RequirementType`. Hibernate puede detectar cambios en una entidad administrada, producir SQL al hacer `flush` y comprobar la columna `version` en una actualización. Un `flush` sincroniza cambios con la BD dentro de la transacción abierta. La confirmación hace duradero el conjunto.

Spring Data implementa interfaces como `HourlyRateRepository`. Su consulta de lectura selecciona campos y calcula disponibilidad a partir del estado de tarifa y período. El servicio transforma la proyección en `RateView` dentro de una transacción de lectura. Open Session in View está deshabilitado y Thymeleaf recibe los datos preparados. Para auditoría, `CatalogAuditInsert` llama directamente a `EntityManager.persist`.

## Migraciones aplicadas por la aplicación

| Versión | Contenido |
| --- | --- |
| [V1](../../../src/main/resources/db/migration/V1__initialize_application_namespace.sql) | Crea `demandflow`, propiedad del migrador. Retira acceso de `PUBLIC` al esquema y concede `USAGE` al rol de aplicación. |
| [V2](../../../src/main/resources/db/migration/V2__create_tariff_catalog.sql) | Crea los períodos, tipos fijos y tarifas. Incorpora exclusión GiST sobre rangos inclusivos, claves foráneas y unicidad período/tipo, además de controles de importe, fechas y versión. |
| [V3](../../../src/main/resources/db/migration/V3__create_catalog_audit.sql) | Crea la auditoría, sus FK y comprobaciones. Concede lectura al rol de aplicación y escrituras limitadas por objeto y columna. La aplicación puede anexar eventos y carece de permisos para editarlos o borrarlos. |

Hibernate usa `ddl-auto=validate`, así que contrasta sus mapeos con el esquema ya migrado. Flyway valida migraciones, con `clean` deshabilitado y `baseline-on-migrate` y `out-of-order` desactivados. Los dos fixtures V4 en [recursos de prueba](../../../src/test/resources/migrations/) ensayan evolución y fallo de migración. El esquema productivo se deriva de V1–V3.

## Relaciones físicas

```mermaid
erDiagram
    TARIFF_PERIOD ||--o{ HOURLY_RATE : contiene
    REQUIREMENT_TYPE ||--o{ HOURLY_RATE : clasifica
    TARIFF_PERIOD |o--o{ CATALOG_AUDIT_EVENT : "referencia por period_id"
    HOURLY_RATE |o--o{ CATALOG_AUDIT_EVENT : "referencia por rate_id"
```

El ER muestra por separado las FK opcionales de auditoría. `ck_catalog_audit_entity` exige exactamente una, según `entity_type`. El par `mutation_id, field` es único. En Java, `CatalogAuditEvent` guarda los identificadores como valores escalares. `HourlyRate` sí usa asociaciones JPA y mantiene sus columnas de unión no actualizables. La unicidad del par período/tipo y la exclusión de fechas incluyen filas inactivas.

El [modelo conceptual aprobado](../../architecture/data-model.md) explica el diseño funcional completo. Consulta las fichas de [entidades](referencia-java/tariffs-domain.md), [repositorios](referencia-java/tariffs-persistence.md) y [auditoría](referencia-java/audit.md).
