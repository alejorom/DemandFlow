# Dominio de tarifas

Paquete `io.github.alejorom.demandflow.tariffs.domain`. Las entidades aplican reglas locales. Los servicios y PostgreSQL resuelven reglas que requieren comparar varias filas.

## TariffPeriod

[TariffPeriod](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/domain/TariffPeriod.java).

**Para empezar**. Piensa en un período como una etiqueta y dos días del calendario. La clase decide si esos datos son válidos por sí mismos antes de comparar el período con otras filas.

+**Responsabilidad**. Entidad para una vigencia. Usa `LocalDate` para fechas sin hora, con límites finitos del recorrido JDBC y PostgreSQL.

**Atributos y anotaciones**. `id: Long` se genera por identidad. `label: String` se limita a 100 caracteres. `startDate` y `endDate` son `LocalDate` con tipo JDBC explícito. `active: boolean` inicia en `true`. `version: Long` usa `@Version`. `@Entity` y `@Table` mapean `demandflow.tariff_period`.

**Constructores y métodos**. `TariffPeriod()` protegido permite la materialización JPA. `TariffPeriod(String label, LocalDate startDate, LocalDate endDate)` aplica `edit`. `normalizeLabel(String)` devuelve la etiqueta sin espacios exteriores. `parseDate(String)` devuelve una fecha ISO representable. `edit(String, LocalDate, LocalDate)` devuelve si cambió la etiqueta o alguna fecha. Las entradas nulas, fuera de rango o el intervalo inválido producen `IllegalArgumentException`. El fin inclusivo requiere que PostgreSQL pueda representar el día siguiente. `deactivate()` y `reactivate()` cambian el estado y devuelven `void`. Una transición redundante lanza `CatalogConflictException`. Reactivar revalida etiqueta y fechas. Los accesores devuelven el campo del mismo nombre.

**Ejemplo**. Un intervalo con inicio y fin el 2030-03-10 es válido. Un solapamiento con otra fila se comprueba en el servicio y en V2.

**Código del repositorio**.

```java
@Version
@Column(nullable = false)
private Long version;
```

`@Version` indica a JPA qué campo usa Hibernate para detectar una actualización concurrente. Además, el servicio compara esa versión con la que llegó del formulario para detectar una página que se abrió antes de otro cambio.

**Trazabilidad**. HU-001, RN-001/010/040, RF-PER-002/004, ADR-004, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md).

**Escenario y prueba existente**. [Período de un día](../../../../openspec/specs/tariff-periods/spec.md#scenario-período-de-un-día). [PeriodDomainTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodDomainTests.java), `inclusiveIntervalsHaveFlexibleDuration`. Incluye un caso donde el inicio y el fin coinciden.

## HourlyRate

[HourlyRate](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/domain/HourlyRate.java).

**Para empezar**. Para representar dinero conviene poder leer y comparar los decimales con exactitud. Una tarifa sabe cuánto vale y si está activa. El servicio cruza ese estado con el del período para determinar la disponibilidad.

+**Responsabilidad**. Entidad de tarifa por período y tipo. Usa `BigDecimal` para conservar precisión decimal.

**Atributos y anotaciones**. `id: Long` se genera por identidad. `period: TariffPeriod` y `type: RequirementType` son `@ManyToOne` perezosas y obligatorias con `@JoinColumn(updatable = false)`. `amountCop: BigDecimal` mapea `NUMERIC(15,2)`, `active: boolean` inicia en `true` y `version: Long` usa `@Version`. `@Entity` y `@Table` mapean `demandflow.hourly_rate`.

**Constructores y métodos**. `HourlyRate()` protegido lo usa JPA. `HourlyRate(TariffPeriod period, RequirementType type, BigDecimal amountCop)` exige ambas referencias y un importe válido. `parseAmount(String)` convierte el texto y `validateAmount(BigDecimal)` exige valor positivo, hasta dos decimales y máximo `9999999999999.99`. Ambos devuelven escala 2 y lanzan `IllegalArgumentException` ante entradas inválidas. `correctAmount(BigDecimal)` devuelve si cambió el valor económico y aplica la misma validación. `deactivate()` y `reactivate()` devuelven `void` y rechazan estados redundantes con `CatalogConflictException`. Reactivar revalida el importe. Los accesores devuelven los campos y el estado individual.

**Ejemplo**. Corregir `150.00` con `150.0` devuelve `false`; `150.001` se rechaza antes de guardar. La condición de período activo para alta o reactivación se comprueba en el servicio.

**Código del repositorio**.

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "period_id", nullable = false, updatable = false)
private TariffPeriod period;
```

En Java, `period` es una referencia a un objeto. En PostgreSQL, `period_id` es la clave foránea. `LAZY` permite diferir la carga de la vigencia. `updatable = false` indica que Hibernate excluye esa columna de las actualizaciones de la tarifa.

**Trazabilidad**. HU-002, RN-003/026, RF-MON-001/004/005, RF-TAR-001/002, ADR-004/006, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md) y [RateValueTests](../../../../src/test/java/io/github/alejorom/demandflow/RateValueTests.java), `correctionKeepsAssociationsAndEqualEconomicValuesDoNotMutate`.

**Escenario y prueba existente**. [Escala excesiva](../../../../openspec/specs/hourly-rates/spec.md#scenario-escala-excesiva). [RateValueTests](../../../../src/test/java/io/github/alejorom/demandflow/RateValueTests.java), `invalidAmountsAreRejectedWithoutRounding`. Rechaza entradas de escala excesiva sin redondearlas.

## RequirementType

[RequirementType](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/domain/RequirementType.java).

**Para empezar**. En el formulario, `Soporte` y `Feature` son opciones con identificadores estables cargadas por la migración. Esta entidad permite leer esos valores desde Java.

+**Responsabilidad**. Entidad de solo lectura en el catálogo. V2 carga `Soporte` y `Feature`.

**Atributos y anotaciones**. `id: Short` es `@Id` sin generación automática. `code: String` es único y `name: String` es el nombre. Ambos son obligatorios y de longitud máxima 7. `@Entity` y `@Table` mapean `demandflow.requirement_type`.

**Constructor, métodos y ejemplo**. JPA usa el constructor protegido sin argumentos. `getId()`, `getCode()` y `getName()` devuelven los valores cargados. El lector de tipos usa, por ejemplo, la fila ID 1 para la opción `Soporte`.

**Trazabilidad**. HU-002, RN-003, RF-TAR-002, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), [CatalogSchemaIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogSchemaIT.java).

**Escenario y prueba existente**. [Alta con referencias válidas](../../../../openspec/specs/hourly-rates/spec.md#scenario-alta-con-referencias-válidas). [CatalogApplicationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogApplicationIT.java), `ratesRequireFixedExistingReferencesActivePeriodExactAmountAndGlobalUniqueness`. Comprueba los tipos permitidos al guardar tarifas.

## CatalogConflictException

[CatalogConflictException](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/domain/CatalogConflictException.java).

**Para empezar**. Al intentar desactivar una tarifa ya inactiva, el dominio puede devolver un motivo con nombre. Eso permite presentar el conflicto sin adivinar su significado a partir de un mensaje.

+**Responsabilidad**. Excepción de negocio que extiende `IllegalStateException`. Transporta un motivo explícito que el traductor puede clasificar.

**Atributos y métodos**. `reason: Reason` es final. `CatalogConflictException(Reason reason)` construye la excepción para un motivo presente. `reason()` devuelve el valor. El tipo carece de anotaciones y dependencias de Spring.

**Ejemplo y trazabilidad**. Al desactivar dos veces una tarifa se produce `REDUNDANT_STATE`. HU-001/002, RF-CON-005, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md) y [CatalogFailureTranslatorTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogFailureTranslatorTests.java), `businessConflictsUseExplicitReasons`.

**Escenario y prueba existente**. [Transición redundante](../../../../openspec/specs/hourly-rates/spec.md#scenario-transición-redundante). [CatalogApplicationIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogApplicationIT.java), `normalizedNoOpsAndEveryRejectionFamilyPreserveRowsVersionsAndAuditExactly`. Comprueba que los rechazos, incluidas transiciones redundantes, preservan los datos y su auditoría.

### Reason

Enum de motivos funcionales. `PERIOD_OVERLAP` señala superposición, `RATE_DUPLICATE` un par repetido, `PERIOD_INACTIVE` una operación que exige período activo y `REDUNDANT_STATE` una transición al estado ya vigente.
