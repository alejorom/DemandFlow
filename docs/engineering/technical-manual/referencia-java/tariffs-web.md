# Adaptadores web de tarifas

Paquete `io.github.alejorom.demandflow.tariffs.web`. La [tabla de rutas y resultados](../presentacion-web.md) describe el contrato observable. Los métodos de los controladores devuelven modelos y vistas. En los métodos de escritura, `BindingResult` reúne errores del formulario y `HttpServletRequest` permite examinar los parámetros recibidos. `@PathVariable` obtiene el ID de la URL y `@Valid @ModelAttribute("form")` vincula y valida el DTO.

## PeriodController

[PeriodController](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/PeriodController.java). **Responsabilidad y dependencias**. Clase `@Controller` para vigencias, con `@RequestMapping("/tariffs/periods")`. El constructor recibe `periods: TariffPeriodService` y `failures: CatalogFailureTranslator`. Spring registra la clase mediante la configuración persistente.

**Métodos de lectura**. `list()` presenta `periods`. `newPeriod()` prepara `PeriodForm`. `detail(Long id)` carga el detalle y un `StateForm`. `edit(Long id)` del GET prepara `PeriodForm.Edit` con etiqueta, fechas y versión. Las cuatro operaciones usan `@GetMapping` y devuelven `ModelAndView`.

**Métodos de escritura**. `create(PeriodForm, BindingResult, HttpServletRequest)` solicita el alta. `update(Long id, PeriodForm.Edit, BindingResult, HttpServletRequest)` edita. `deactivate` y `reactivate` reciben `Long id, StateForm, BindingResult, HttpServletRequest` y delegan en `changeState`. Los métodos `@PostMapping` devuelven formulario, detalle, error o redirección. `formBinding(WebDataBinder)` aplica una lista según el DTO mediante `@InitBinder`; `saved(PeriodView)` construye la redirección. Un contexto ausente produce `EntityNotFoundException` hacia el advice. Los fallos del comando se clasifican en `CatalogWebSupport`.

**Ejemplo y trazabilidad**. Un cambio de etiqueta exitoso redirige al detalle. HU-001, RN-010/041, ADR-005/007, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), «Alta válida por formulario», [PeriodMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodMvcTests.java) y [PeriodWebIT](../../../../src/test/java/io/github/alejorom/demandflow/PeriodWebIT.java).

## RateController

[RateController](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/RateController.java). **Responsabilidad y dependencias**. Clase `@Controller` con `@RequestMapping("/tariffs/rates")`. El constructor recibe `rates: HourlyRateService`, `periods: TariffPeriodService` y `failures: CatalogFailureTranslator`.

**Métodos de lectura**. `list()` presenta `rates`. `newRate()` prepara `RateForm.Create` y `options(ModelAndView)` añade períodos y tipos. `detail(Long id)` incluye `StateForm`. `edit(Long id)` prepara `RateForm.Edit` con importe y versión. Los `@GetMapping` devuelven `ModelAndView`.

**Métodos de escritura**. `create(RateForm.Create, BindingResult, HttpServletRequest)` solicita alta. `update(Long id, RateForm.Edit, BindingResult, HttpServletRequest)` corrige el importe. `deactivate` y `reactivate` reciben `Long id, StateForm, BindingResult, HttpServletRequest` y delegan en `changeState`. Los `@PostMapping` devuelven formulario, detalle, error o redirección. `formBinding(WebDataBinder)` limita la entrada mediante `@InitBinder` y `saved(RateView)` construye la redirección. Si falta el contexto de la tarifa, `EntityNotFoundException` llega al advice. Los fallos del comando se clasifican en `CatalogWebSupport`.

**Ejemplo y trazabilidad**. El formulario de edición conserva las referencias y admite únicamente importe y versión como campos de negocio. HU-002, RN-003/026, RF-TAR-001/002, ADR-005/007, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), «Intento de reasignación», [RateMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/RateMvcTests.java) y [RateWebIT](../../../../src/test/java/io/github/alejorom/demandflow/RateWebIT.java).

## PeriodForm

[PeriodForm](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/PeriodForm.java). **Responsabilidad y atributos**. Clase DTO con constructor sin argumentos implícito y campos `label`, `startDate` y `endDate` de tipo `String`. Conserva texto recibido para volver a mostrarlo. Los accesores leen o asignan los campos del mismo nombre.

**Métodos y anotaciones**. `isValidLabel()` y `isValidDates()` usan `@AssertTrue` y devuelven booleanos al validar contra `TariffPeriod`. `normalizedLabel()` devuelve la etiqueta normalizada. `start()` y `end()` devuelven `LocalDate`. Los conversores pueden lanzar `IllegalArgumentException` ante datos inválidos.

**Ejemplo y trazabilidad**. Una fecha imposible vuelve al formulario con el texto que se recibió. HU-001, RN-001/010, RF-PER-002/004, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md) y [PeriodMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodMvcTests.java).

### PeriodForm.Edit

Clase estática que añade `expectedVersion: Long` con `@NotNull` y `@PositiveOrZero`. Sus accesores permiten conservar la versión leída y enviarla con la edición.

## RateForm

[RateForm](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/RateForm.java). **Responsabilidad y atributos**. Clase DTO con constructor sin argumentos implícito. Guarda `amountCOP: String` con los accesores `getAmountCOP()` y `setAmountCOP(String)`. El controlador usa las variantes de alta y edición.

**Métodos y anotaciones**. `isValidAmount()` usa `@AssertTrue` y devuelve si el dominio acepta la entrada. `amount()` devuelve el `BigDecimal` convertido por `HourlyRate` y puede lanzar `IllegalArgumentException` si la entrada es inválida.

**Ejemplo y trazabilidad**. El formulario conserva `150.001` para mostrar el error de escala. HU-002, RF-MON-001/004/005, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md) y [RateMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/RateMvcTests.java).

### RateForm.Create

Clase estática con `periodId: Long` obligatorio y positivo, y `typeId: Short` obligatorio con valor entre 1 y 2. Usa `@NotNull`, `@Positive`, `@Min` y `@Max`. Los accesores exponen y asignan ambas referencias.

### RateForm.Edit

Clase estática con `expectedVersion: Long` obligatorio y no negativo mediante `@NotNull` y `@PositiveOrZero`. Sus accesores se usan en el formulario de corrección.

## StateForm

[StateForm](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/StateForm.java). **Responsabilidad y atributos**. Clase DTO de baja lógica o reactivación. Su único campo es `expectedVersion: Long`, con `@NotNull` y `@PositiveOrZero`.

**Métodos y ejemplo**. `getExpectedVersion()` devuelve la versión y `setExpectedVersion(Long expectedVersion)` la asigna y devuelve `void`. Los controladores precargan, por ejemplo, la versión 2 en el detalle. La validación de bean comprueba su forma y el servicio compara con la versión vigente.

**Trazabilidad**. HU-001/002, RN-041, RF-CON-005, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md) y [CatalogHttpMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpMvcTests.java), `stateConflictsKeepOriginalVersionForBothActions`.

## CatalogWebSupport

[CatalogWebSupport](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/CatalogWebSupport.java). **Responsabilidad y atributos**. Clase final de paquete, con constructor privado y métodos estáticos. Su `LOG` emite un mensaje fijo en errores internos. Trabaja con tipos MVC y con el traductor de catálogo.

**Métodos**. `bindOnly(WebDataBinder binder, String... fields)` devuelve `void`, limita el binding e incluye el token. `rejectUnexpected(HttpServletRequest request, BindingResult errors, String... fields)` devuelve `void` y registra campos no permitidos o repetidos en `errors`. `form(String view, BindingResult errors)` devuelve `ModelAndView` a partir del modelo de binding. `submit(ModelAndView page, BindingResult errors, CatalogFailureTranslator translator, Supplier<ModelAndView> command)` devuelve la página si hay errores o ejecuta el comando y traduce fallos fuera de la transacción. Relanza denegación de acceso e implementaciones de `ErrorResponse`.

**Ejemplo y trazabilidad**. Con versión obsoleta mantiene los valores y devuelve 409. RF-CON-005, ADR-005/007, [CatalogHttpMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpMvcTests.java), `finalMappingPreservesInputsAndVersionWithoutRetryOrRedirect`.

## CatalogWebExceptionHandler

[CatalogWebExceptionHandler](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/CatalogWebExceptionHandler.java). **Responsabilidad y anotaciones**. Clase sin campos. `@ControllerAdvice` se limita a los dos controladores del catálogo y `@Order(0)` prioriza este handler específico.

**Método y ejemplo**. `missingReference()` usa `@ExceptionHandler(EntityNotFoundException.class)` y `@ResponseStatus(NOT_FOUND)`. Devuelve el nombre de vista `error`, sin parámetros ni excepciones declaradas. Por ejemplo, se aplica al cargar el detalle de un período ausente.

**Trazabilidad**. HU-001/002, ADR-005/007 y [CatalogHttpMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpMvcTests.java), `sharedAdviceMapsMissingReadAndFormContextWithoutChangingSecurity`.
