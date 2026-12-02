# Pruebas y trazabilidad

Para explicar un comportamiento, busca primero su escenario canónico. Después sigue la operación en el código y el método de prueba que comprueba el resultado. El requisito aplicable y el ADR explican de dónde sale la decisión. La [matriz funcional](../../requirements/traceability-matrix.md) reúne las relaciones entre HU, RN y RF. La [estrategia de pruebas](../testing-strategy.md) establece los criterios de ingeniería.

## Niveles de comprobación

| Nivel | Ejemplos y alcance |
| --- | --- |
| Dominio y componentes | `PeriodDomainTests`, `RateValueTests`, `AuditWriterTests` y `CatalogFailureTranslatorTests` verifican datos, cambios, diferencias y clasificación. Un reloj fijo permite probar auditoría sin depender de la hora real. |
| MVC y seguridad | `PeriodMvcTests`, `RateMvcTests`, `CatalogHttpMvcTests` y `WebSafetyTests` ejercitan binding, vistas, controles y respuestas HTTP. |
| Arranque y JAR | `DefaultStartupTests`, `PersistenceConfigurationTests`, `JarStartupIT` y `JarFailuresIT` cubren perfiles, configuración, empaquetado ejecutable y fallos controlados. |
| PostgreSQL e integración | `MigrationEvolutionIT`, `CatalogPersistenceIT`, `CatalogAuditSchemaIT`, `CatalogStateConcurrencyIT` y `CatalogCommandAtomicityIT` cubren esquema, permisos, bloqueos y confirmación o rollback. `PeriodWebIT`, `RateWebIT` y `CatalogHttpIT` cubren flujos desde la capa HTTP. `ComposePersistenceIT` verifica el entorno de prueba aislado. |

Desde la raíz, `mvnw.cmd test` ejecuta Surefire y `mvnw.cmd package` incluye la verificación predeterminada y empaqueta. `mvnw.cmd -Ppersistence-it verify` añade Failsafe con infraestructura temporal cuando corresponde, según la [guía operativa](../local-persistence-guide.md). Los perfiles de Maven y Spring cumplen funciones distintas.

## Ejemplos de trazabilidad

| Capacidad y escenario | Código y referencias funcionales | Caso existente |
| --- | --- | --- |
| [application-startup: Arranque sin infraestructura de persistencia](../../../openspec/specs/application-startup/spec.md#scenario-arranque-sin-infraestructura-de-persistencia) | `DemandFlowApplication`, propiedades predeterminadas y ADR-002/007. | [`DefaultStartupTests`](../../../src/test/java/io/github/alejorom/demandflow/DefaultStartupTests.java), `persistenceRequiresDeliberateActivation`. |
| [local-persistence: Segundo arranque sin cambios de migración](../../../openspec/specs/local-persistence/spec.md#scenario-segundo-arranque-sin-cambios-de-migración) | Flyway, versiones V1–V3 y ADR-003/004. | [`MigrationEvolutionIT`](../../../src/test/java/io/github/alejorom/demandflow/MigrationEvolutionIT.java), `emptyDatabaseMigratesExactlyV1V2V3AndSecondRunDoesNothing`. |
| [tariff-periods: Escrituras concurrentes superpuestas](../../../openspec/specs/tariff-periods/spec.md#scenario-escrituras-concurrentes-superpuestas) | `TariffPeriodService`, `overlaps` y `ex_tariff_period_dates`. HU-001, RN-040, RF-PER-002/004, RF-CON-004/005 y ADR-004. | [`CatalogUniquenessConcurrencyIT`](../../../src/test/java/io/github/alejorom/demandflow/CatalogUniquenessConcurrencyIT.java), `concurrentOverlappingPeriodsReachExclusionAndOnlyOneCommits`. |
| [hourly-rates: Corrección bajo período inactivo](../../../openspec/specs/hourly-rates/spec.md#scenario-corrección-bajo-período-inactivo) | `HourlyRateService.correctAmount`. HU-002, RN-026/027/028, RF-TAR-001 y ADR-006. | [`CatalogApplicationIT`](../../../src/test/java/io/github/alejorom/demandflow/CatalogApplicationIT.java), `correctionsPreserveIdentityAssociationsAndAllStateCombinationsWhileTransitionsStayExplicit`. |
| [catalog-audit: Fallo al guardar auditoría](../../../openspec/specs/catalog-audit/spec.md#scenario-fallo-al-guardar-auditoría) | Transacción de servicio, `CatalogAuditWriter`, `CatalogAuditInsert`. HU-001/002, RN-028, RF-CON-003/005 y ADR-004/006. | [`CatalogCommandAtomicityIT`](../../../src/test/java/io/github/alejorom/demandflow/CatalogCommandAtomicityIT.java), `everyCommandRollsBackOnBusinessAuditAndCommitFailuresAndNeverReturnsPrematureSuccess`. |
| [hourly-rates: CSRF inválido y salida HTML](../../../openspec/specs/hourly-rates/spec.md#scenario-csrf-inválido-y-salida-html) | Cadena de filtros, binding y plantillas. HU-002, RF-CON-005 y ADR-005/007. | [`RateMvcTests`](../../../src/test/java/io/github/alejorom/demandflow/RateMvcTests.java), `everyPostRejectsAbsentAndInvalidCsrfAndAcceptsValidCsrf` y `allReadsShowImmutableReferencesInactiveStateAndAvailabilityWithEscapedLabels`. |
| Rollback observable desde HTTP en [catalog-audit](../../../openspec/specs/catalog-audit/spec.md). | Servicio transaccional, `CatalogWebSupport` y vista de error. HU-001/002, RN-028 y ADR-006/007. | [`CatalogHttpIT`](../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpIT.java), `everyHttpCommandRollsBackOnAuditBusinessAndDeferredCommitFailures`. |

## Evidencia y alcance de esta edición

Los archivos archivados de [init-project-skeleton](../../../openspec/changes/archive/2026-11-20-init-project-skeleton/evidence.md), [setup-database](../../../openspec/changes/archive/2026-11-25-setup-database/evidence.md) y [manage-tariffs](../../../openspec/changes/archive/2026-12-01-manage-tariffs/evidence.md) registran ejecuciones históricas. La [matriz de tareas de manage-tariffs](../../../openspec/changes/archive/2026-12-01-manage-tariffs/tasks.md) permite seguir casos concretos de los 71 escenarios del incremento. Para evidencia de escritorio y móvil, consulta [after-csp-verified](../../../openspec/changes/archive/2026-12-01-manage-tariffs/evidence/8.3/after-csp-verified/).

La elaboración del manual consiste en inspección y contraste de fuentes y verificaciones documentales. Los ejemplos son ilustrativos. Las pruebas Java y la infraestructura descritas aquí corresponden a archivos existentes y evidencias históricas.
