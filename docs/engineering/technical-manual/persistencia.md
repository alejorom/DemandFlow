# Persistencia

Con `persistence`, Flyway y la aplicación se conectan con roles distintos. El bootstrap de Compose prepara roles e `infra` en la inicialización de PostgreSQL. Flyway utiliza `demandflow_migrator` y `infra.flyway_schema_history`. La aplicación utiliza `demandflow_app` para operar el catálogo, registrar demandas y anexar auditoría. La [guía de persistencia local](../local-persistence-guide.md) contiene los procedimientos de entorno, migración y recuperación.

## De una entidad a PostgreSQL

JPA define el contrato de mapeo. Hibernate lo implementa. Por ejemplo, `@Entity` y `@Table` vinculan `HourlyRate` con `demandflow.hourly_rate` y `Demand` con `demandflow.demand`. `@ManyToOne` representa las referencias Java de `HourlyRate` a `TariffPeriod` y `RequirementType`, mientras que `Demand` conserva `typeId`, `periodId` y `rateId` como identificadores escalares no actualizables. Hibernate puede detectar cambios en una entidad administrada, producir SQL al hacer `flush` y comprobar la columna `version` en una actualización. Un `flush` sincroniza cambios con la BD dentro de la transacción abierta. La confirmación hace duradero el conjunto.

Spring Data implementa interfaces como `HourlyRateRepository` y `DemandRepository`. La consulta de lectura del catálogo selecciona campos y calcula disponibilidad a partir del estado de tarifa y período; el servicio transforma la proyección en `RateView` dentro de una transacción de lectura. Open Session in View está deshabilitado y Thymeleaf recibe los datos preparados. Para auditoría, `CatalogAuditInsert` y `DemandAuditInsert` llaman directamente a `EntityManager.persist` bajo propagación obligatoria (`Propagation.MANDATORY`); `DemandAuditEvent` mapea `demandId` escalar y columnas JSONB (`before_state` y `after_state`).

## Migraciones aplicadas por la aplicación

| Versión | Contenido |
| --- | --- |
| [V1](../../../src/main/resources/db/migration/V1__initialize_application_namespace.sql) | Crea `demandflow`, propiedad del migrador. Retira acceso de `PUBLIC` al esquema y concede `USAGE` al rol de aplicación. |
| [V2](../../../src/main/resources/db/migration/V2__create_tariff_catalog.sql) | Crea los períodos, tipos fijos y tarifas. Incorpora exclusión GiST sobre rangos inclusivos, claves foráneas y unicidad período/tipo, además de controles de importe, fechas y versión. |
| [V3](../../../src/main/resources/db/migration/V3__create_catalog_audit.sql) | Crea la auditoría de catálogo, sus FK y comprobaciones. Concede lectura al rol de aplicación y escrituras limitadas por objeto y columna. La aplicación puede anexar eventos y carece de permisos para editarlos o borrarlos. |
| [V4](../../../src/main/resources/db/migration/V4__create_demands_and_audit.sql) | Añade unicidad `(id, period_id, type_id)` en `hourly_rate` y crea `demand` y `demand_audit_event`. Incluye unicidad global de `jira_key`, FK compuesta a `hourly_rate`, índice `ix_demand_period`, restricciones de formato JIRA y rangos monetarios/horas, y auditoría `CREATE` con `after_state` JSONB y `before_state` nulo. Concede `SELECT`, `INSERT` por columna y `USAGE` de secuencias a `demandflow_app`, sin `UPDATE`, `DELETE` ni `TRUNCATE`. |

Hibernate usa `ddl-auto=validate`, así que contrasta sus mapeos con el esquema ya migrado. Flyway valida migraciones, con `clean` deshabilitado y `baseline-on-migrate` y `out-of-order` desactivados. Los dos fixtures V4 en [recursos de prueba](../../../src/test/resources/migrations/) ensayan evolución y fallo de migración aislados de la migración productiva. El esquema productivo se deriva de V1–V4 y su evolución desde cero, desde V3 con datos existentes y ante fallos atómicos se comprueba en `MigrationEvolutionIT` y `DemandSchemaIT`.

## Relaciones físicas

```mermaid
erDiagram
    TARIFF_PERIOD ||--o{ HOURLY_RATE : contiene
    REQUIREMENT_TYPE ||--o{ HOURLY_RATE : clasifica
    TARIFF_PERIOD |o--o{ CATALOG_AUDIT_EVENT : "referencia por period_id"
    HOURLY_RATE |o--o{ CATALOG_AUDIT_EVENT : "referencia por rate_id"
    HOURLY_RATE ||--o{ DEMAND : "referencia compuesta"
    TARIFF_PERIOD ||--o{ DEMAND : "indexado por period_id"
    DEMAND ||--o{ DEMAND_AUDIT_EVENT : "audita por demand_id"
```

El ER muestra por separado las FK opcionales de auditoría de catálogo. `ck_catalog_audit_entity` exige exactamente una, según `entity_type`. El par `mutation_id, field` es único. En `demand`, la FK compuesta `fk_demand_rate_combination` sobre `(rate_id, period_id, type_id)` garantiza coherencia con `uq_hourly_rate_id_period_type`, `uq_demand_jira_key` reserva la clave canónica globalmente (activas e inactivas) e `ix_demand_period` respalda la consulta por vigencia. En `demand_audit_event`, `ck_demand_audit_before` exige `before_state IS NULL` y `ck_demand_audit_after` exige un objeto JSONB para eventos `CREATE` de origen `LOCAL_USER`. En Java, `CatalogAuditEvent`, `Demand` y `DemandAuditEvent` guardan los identificadores de referencia como valores escalares; `HourlyRate` sí usa asociaciones JPA y mantiene sus columnas de unión no actualizables. La unicidad del par período/tipo y la exclusión de fechas incluyen filas inactivas.

El [modelo conceptual aprobado](../../architecture/data-model.md) explica el diseño funcional completo. Consulta las fichas de [entidades](referencia-java/tariffs-domain.md), [repositorios](referencia-java/tariffs-persistence.md) y [auditoría](referencia-java/audit.md).
