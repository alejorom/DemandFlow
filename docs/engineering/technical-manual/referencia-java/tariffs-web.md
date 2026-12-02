# Adaptadores web de tarifas

Paquete `io.github.alejorom.demandflow.tariffs.web`. La [tabla de rutas y resultados](../presentacion-web.md) describe el contrato observable. Los métodos de los controladores devuelven modelos y vistas. En los métodos de escritura, `BindingResult` reúne errores del formulario y `HttpServletRequest` permite examinar los parámetros recibidos. `@PathVariable` obtiene el ID de la URL y `@Valid @ModelAttribute("form")` vincula y valida el DTO.

## PeriodController

[PeriodController](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/PeriodController.java).

**Para empezar**. Cuando abres el detalle de un período, este controlador pide los datos al servicio y elige la plantilla que se convertirá en HTML. Cuando envías un formulario, traduce el resultado de la escritura en una página o una redirección.

+**Responsabilidad y dependencias**. Clase `@Controller` para vigencias, con `@RequestMapping("/tariffs/periods")`. El constructor recibe `periods: TariffPeriodService` y `failures: CatalogFailureTranslator`. Spring registra la clase mediante la configuración persistente.

**Métodos de lectura**. `list()` presenta `periods`. `newPeriod()` prepara `PeriodForm`. `detail(Long id)` carga el detalle y un `StateForm`. `edit(Long id)` del GET prepara `PeriodForm.Edit` con etiqueta, fechas y versión. Las cuatro operaciones usan `@GetMapping` y devuelven `ModelAndView`.

**Métodos de escritura**. `create(PeriodForm, BindingResult, HttpServletRequest)` solicita el alta. `update(Long id, PeriodForm.Edit, BindingResult, HttpServletRequest)` edita. `deactivate` y `reactivate` reciben `Long id, StateForm, BindingResult, HttpServletRequest` y delegan en `changeState`. Los métodos `@PostMapping` devuelven formulario, detalle, error o redirección. `formBinding(WebDataBinder)` aplica una lista según el DTO mediante `@InitBinder`; `saved(PeriodView)` construye la redirección. Un contexto ausente produce `EntityNotFoundException` hacia el advice. Los fallos del comando se clasifican en `CatalogWebSupport`.

**Código del repositorio**.

```java
public PeriodController(TariffPeriodService periods, CatalogFailureTranslator failures) {
    this.periods = periods;
    this.failures = failures;
}
```

Spring proporciona ambas dependencias al construir el controlador. `this.periods` designa el campo del objeto y `periods` el parámetro recibido. En una prueba MVC se puede suministrar un servicio simulado para observar qué invoca el controlador.

```java
@GetMapping
ModelAndView list() { return new ModelAndView("tariffs/periods/list", "periods", periods.list()); }
```

`@GetMapping` asocia este método con un GET en la ruta base del controlador. `periods.list()` devuelve los datos del servicio. `ModelAndView` envía esos datos bajo la clave `periods` a la plantilla `tariffs/periods/list`.

**Ejemplo y trazabilidad**. Un cambio de etiqueta exitoso redirige al detalle. HU-001, RN-010/041, ADR-005/007, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), «Alta válida por formulario», [PeriodMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodMvcTests.java) y [PeriodWebIT](../../../../src/test/java/io/github/alejorom/demandflow/PeriodWebIT.java).

**Escenario y prueba existente**. [Alta válida por formulario](../../../../openspec/specs/tariff-periods/spec.md#scenario-alta-válida-por-formulario). [PeriodMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodMvcTests.java), `generatedFormTokenWorksAndCreationRedirectsAfterServiceReturns`. Comprueba el envío con el token generado y la redirección tras volver del servicio.

## RateController

[RateController](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/RateController.java).

**Para empezar**. Este controlador prepara la pantalla de tarifas con las opciones que necesita. En la pantalla de corrección enseña el período y el tipo como datos fijos, mientras recibe el importe y la versión que se envían.

+**Responsabilidad y dependencias**. Clase `@Controller` con `@RequestMapping("/tariffs/rates")`. El constructor recibe `rates: HourlyRateService`, `periods: TariffPeriodService` y `failures: CatalogFailureTranslator`.

**Métodos de lectura**. `list()` presenta `rates`. `newRate()` prepara `RateForm.Create` y `options(ModelAndView)` añade períodos y tipos. `detail(Long id)` incluye `StateForm`. `edit(Long id)` prepara `RateForm.Edit` con importe y versión. Los `@GetMapping` devuelven `ModelAndView`.

**Métodos de escritura**. `create(RateForm.Create, BindingResult, HttpServletRequest)` solicita alta. `update(Long id, RateForm.Edit, BindingResult, HttpServletRequest)` corrige el importe. `deactivate` y `reactivate` reciben `Long id, StateForm, BindingResult, HttpServletRequest` y delegan en `changeState`. Los `@PostMapping` devuelven formulario, detalle, error o redirección. `formBinding(WebDataBinder)` limita la entrada mediante `@InitBinder` y `saved(RateView)` construye la redirección. Si falta el contexto de la tarifa, `EntityNotFoundException` llega al advice. Los fallos del comando se clasifican en `CatalogWebSupport`.

**Ejemplo y trazabilidad**. El formulario de edición conserva las referencias y admite únicamente importe y versión como campos de negocio. HU-002, RN-003/026, RF-TAR-001/002, ADR-005/007, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), «Intento de reasignación», [RateMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/RateMvcTests.java) y [RateWebIT](../../../../src/test/java/io/github/alejorom/demandflow/RateWebIT.java).

**Escenario y prueba existente**. [Intento de reasignación](../../../../openspec/specs/hourly-rates/spec.md#scenario-intento-de-reasignación). [RateMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/RateMvcTests.java), `protectedFieldsAreRejectedOnEditAndStateAndNeverControlAudit`. Comprueba el rechazo de campos protegidos antes de llamar al servicio.

## PeriodForm

[PeriodForm](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/PeriodForm.java).

**Para empezar**. Los valores de un formulario llegan como texto. Este objeto permite comprobarlos y devolverlos a la pantalla si una fecha es imposible o falta la etiqueta.

+**Responsabilidad y atributos**. Clase DTO con constructor sin argumentos implícito y campos `label`, `startDate` y `endDate` de tipo `String`. Conserva texto recibido para volver a mostrarlo. Los accesores leen o asignan los campos del mismo nombre.

**Métodos y anotaciones**. `isValidLabel()` y `isValidDates()` usan `@AssertTrue` y devuelven booleanos al validar contra `TariffPeriod`. `normalizedLabel()` devuelve la etiqueta normalizada. `start()` y `end()` devuelven `LocalDate`. Los conversores pueden lanzar `IllegalArgumentException` ante datos inválidos.

**Ejemplo y trazabilidad**. Una fecha imposible vuelve al formulario con el texto que se recibió. HU-001, RN-001/010, RF-PER-002/004, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md) y [PeriodMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodMvcTests.java).

**Escenario y prueba existente**. [Fechas inválidas o incompletas](../../../../openspec/specs/tariff-periods/spec.md#scenario-fechas-inválidas-o-incompletas). [PeriodMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodMvcTests.java), `invalidDatesAreRejectedInServer`. Comprueba que fechas inválidas se rechazan en el servidor sin escritura.

### PeriodForm.Edit

Clase estática que añade `expectedVersion: Long` con `@NotNull` y `@PositiveOrZero`. Sus accesores permiten conservar la versión leída y enviarla con la edición.

## RateForm

[RateForm](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/RateForm.java).

**Para empezar**. El navegador envía el importe como texto. Guardarlo tal como llegó permite mostrar el valor introducido si tiene demasiados decimales y convertirlo a `BigDecimal` solo cuando cumple las reglas.

+**Responsabilidad y atributos**. Clase DTO con constructor sin argumentos implícito. Guarda `amountCOP: String` con los accesores `getAmountCOP()` y `setAmountCOP(String)`. El controlador usa las variantes de alta y edición.

**Métodos y anotaciones**. `isValidAmount()` usa `@AssertTrue` y devuelve si el dominio acepta la entrada. `amount()` devuelve el `BigDecimal` convertido por `HourlyRate` y puede lanzar `IllegalArgumentException` si la entrada es inválida.

**Ejemplo y trazabilidad**. El formulario conserva `150.001` para mostrar el error de escala. HU-002, RF-MON-001/004/005, [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md) y [RateMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/RateMvcTests.java).

**Escenario y prueba existente**. [Validación omitida en navegador](../../../../openspec/specs/hourly-rates/spec.md#scenario-validación-omitida-en-navegador). [RateMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/RateMvcTests.java), `invalidAmountsAreNeverRoundedAndRawInputSurvivesBothForms`. Comprueba alta y edición con importes inválidos, sin redondeo ni pérdida del texto.

### RateForm.Create

Clase estática con `periodId: Long` obligatorio y positivo, y `typeId: Short` obligatorio con valor entre 1 y 2. Usa `@NotNull`, `@Positive`, `@Min` y `@Max`. Los accesores exponen y asignan ambas referencias.

### RateForm.Edit

Clase estática con `expectedVersion: Long` obligatorio y no negativo mediante `@NotNull` y `@PositiveOrZero`. Sus accesores se usan en el formulario de corrección.

## StateForm

[StateForm](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/StateForm.java).

**Para empezar**. Un botón para activar o desactivar también envía la versión que mostraba la página. Si alguien cambió ese registro mientras la página seguía abierta, el servicio puede detectar la diferencia.

+**Responsabilidad y atributos**. Clase DTO de baja lógica o reactivación. Su único campo es `expectedVersion: Long`, con `@NotNull` y `@PositiveOrZero`.

**Métodos y ejemplo**. `getExpectedVersion()` devuelve la versión y `setExpectedVersion(Long expectedVersion)` la asigna y devuelve `void`. Los controladores precargan, por ejemplo, la versión 2 en el detalle. La validación de bean comprueba su forma y el servicio compara con la versión vigente.

**Trazabilidad**. HU-001/002, RN-041, RF-CON-005, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md).

**Escenario y prueba existente**. [Edición o cambio de estado obsoleto](../../../../openspec/specs/tariff-periods/spec.md#scenario-edición-o-cambio-de-estado-obsoleto). [CatalogHttpMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpMvcTests.java), `stateConflictsKeepOriginalVersionForBothActions`. Comprueba que la respuesta de conflicto conserva la versión enviada en ambas acciones.

## CatalogWebSupport

[CatalogWebSupport](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/CatalogWebSupport.java).

**Para empezar**. Varios formularios comparten la misma forma de devolver errores. Esta clase permite que ambos controladores conserven los valores enviados y respondan con el estado HTTP apropiado.

+**Responsabilidad y atributos**. Clase final de paquete, con constructor privado y métodos estáticos. Su `LOG` emite un mensaje fijo en errores internos. Trabaja con tipos MVC y con el traductor de catálogo.

**Métodos**. `bindOnly(WebDataBinder binder, String... fields)` devuelve `void`, limita el binding e incluye el token. `rejectUnexpected(HttpServletRequest request, BindingResult errors, String... fields)` devuelve `void` y registra campos no permitidos o repetidos en `errors`. `form(String view, BindingResult errors)` devuelve `ModelAndView` a partir del modelo de binding. `submit(ModelAndView page, BindingResult errors, CatalogFailureTranslator translator, Supplier<ModelAndView> command)` devuelve la página si hay errores o ejecuta el comando y traduce fallos fuera de la transacción. Relanza denegación de acceso e implementaciones de `ErrorResponse`.

**Ejemplo y trazabilidad**. Con versión obsoleta mantiene los valores y devuelve 409. RF-CON-005, ADR-005/007, [CatalogHttpMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpMvcTests.java).

**Escenario y prueba existente**. [Correcciones o transiciones concurrentes de tarifa](../../../../openspec/specs/hourly-rates/spec.md#scenario-correcciones-o-transiciones-concurrentes-de-tarifa). [CatalogHttpMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpMvcTests.java), `finalMappingPreservesInputsAndVersionWithoutRetryOrRedirect`. Comprueba la respuesta MVC ante conflictos simulados. La carrera real se prueba por separado.

## CatalogWebExceptionHandler

[CatalogWebExceptionHandler](../../../../src/main/java/io/github/alejorom/demandflow/tariffs/web/CatalogWebExceptionHandler.java).

**Para empezar**. Si pides el detalle de un registro que ya no existe, los dos controladores pueden mostrar la misma página de error con HTTP 404. Una sola pieza define esa respuesta para ambos.

+**Responsabilidad y anotaciones**. Clase sin campos. `@ControllerAdvice` se limita a los dos controladores del catálogo y `@Order(0)` prioriza este handler específico.

**Método y ejemplo**. `missingReference()` usa `@ExceptionHandler(EntityNotFoundException.class)` y `@ResponseStatus(NOT_FOUND)`. Devuelve el nombre de vista `error`, sin parámetros ni excepciones declaradas. Por ejemplo, se aplica al cargar el detalle de un período ausente.

**Trazabilidad**. HU-001/002, ADR-005/007.

**Escenario y prueba existente**. [Tipo o período inválido](../../../../openspec/specs/hourly-rates/spec.md#scenario-tipo-o-período-inválido). [CatalogHttpMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/CatalogHttpMvcTests.java), `sharedAdviceMapsMissingReadAndFormContextWithoutChangingSecurity`. Comprueba el 404 en lecturas y en el contexto del formulario. El rechazo del alta con referencias inválidas se prueba en el servicio.
