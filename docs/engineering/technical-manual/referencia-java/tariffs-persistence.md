# Repositorios de tarifas

Paquete `io.github.alejorom.demandflow.tariffs.persistence`. Son interfaces sin campos de instancia. Spring Data genera sus implementaciones mediante `Repository<T, ID>` en el perfil persistente. Los parámetros de ID representan claves presentes. Un `Optional` vacío expresa ausencia. Los fallos JPA o SQL se propagan al servicio.

## TariffPeriodRepository

[TariffPeriodRepository](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/persistence/TariffPeriodRepository.java). **Responsabilidad**. Interfaz de vigencias que usa `TariffPeriod`. Ofrece lectura, alta y consultas para la integridad concurrente.

**Métodos**. `save(TariffPeriod period)` devuelve la entidad guardada. `findById(Long id)` devuelve `Optional<TariffPeriod>` y `findAllByOrderByIdAsc()` devuelve `List<TariffPeriod>`. `overlaps(LocalDate startDate, LocalDate endDate, Long excludedId)` aplica `@Query` con parámetros nombrados para devolver si los rangos comparten una fecha. Un `excludedId` nulo incluye todas las filas. `findByIdForUpdate(Long id)` devuelve `Optional<TariffPeriod>` y usa `@Lock(PESSIMISTIC_WRITE)` dentro de la transacción.

**Ejemplo y trazabilidad**. El servicio excluye el ID de la misma vigencia al editar. HU-001, RF-PER-002/004, ADR-004, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md) y [CatalogPersistenceIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogPersistenceIT.java), `periodRepositoryTakesRealRowLockWithoutIncrementingVersion`.

## HourlyRateRepository

[HourlyRateRepository](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/persistence/HourlyRateRepository.java). **Responsabilidad**. Interfaz para escrituras, lecturas y proyecciones de `HourlyRate`.

**Métodos**. `save(HourlyRate rate)` devuelve la entidad guardada. `findById(Long id)` devuelve `Optional<HourlyRate>` y `findAllByOrderByIdAsc()` las entidades por ID. `existsByPeriod_IdAndType_Id(Long periodId, Short typeId)` devuelve si el par existe. `findPeriodIdById(Long id)` usa `@Query` para devolver `Optional<Long>` con el ID escalar. `readCatalog(Long id)` usa `@Query` para devolver `List<RateRead>`. Con `null` devuelve todo el catálogo ordenado por ID. Sus referencias usan `@Param`.

**Ejemplo y trazabilidad**. Entre la proyección del ID del período y la lectura de la tarifa, el servicio bloquea la vigencia. HU-002, RF-TAR-002/003, ADR-004, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), [CatalogCommandTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogCommandTests.java) y [CatalogPersistenceIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogPersistenceIT.java).

### RateRead

Interfaz de proyección. Los accesores exponen ID de tarifa y período, etiqueta, ID y nombre de tipo, importe, ambos estados, disponibilidad y versión. `isAvailable()` obtiene el cálculo de la consulta que combina los dos estados. La proyección se convierte a `RateView`.

## RequirementTypeRepository

[RequirementTypeRepository](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/persistence/RequirementTypeRepository.java). **Responsabilidad y métodos**. Interfaz de lectura de `RequirementType`. `findById(Short id)` devuelve `Optional<RequirementType>` y `findAllByOrderByIdAsc()` devuelve `List<RequirementType>`. Carece de métodos de escritura y de anotaciones especiales de consulta.

**Ejemplo y trazabilidad**. El servicio obtiene las dos opciones del formulario de alta. HU-002, RN-003, RF-TAR-002, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), [CatalogApplicationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogApplicationIT.java) y [CatalogAuditSchemaIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogAuditSchemaIT.java), `runtimeCanWriteOnlyApprovedColumnsAndCannotAlterHistoryOrFixedTypes`.
