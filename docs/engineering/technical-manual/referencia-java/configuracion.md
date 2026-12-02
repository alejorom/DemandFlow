# Arranque y configuración Java

Paquetes `io.github.alejorom.demandflow` y `io.github.alejorom.demandflow.config`. Véase [arranque y configuración](../arranque-y-configuracion.md).

## DemandFlowApplication

[DemandFlowApplication](../../../../src/main/java/io/github/alejorom/demandflow/DemandFlowApplication.java). **Responsabilidad**. Clase principal. Arranca Spring y deja que la configuración persistente decida cuándo registrar el catálogo.

**Atributos y anotaciones**. Sin estado de instancia. `@SpringBootApplication` excluye `UserDetailsServiceAutoConfiguration`. `@ComponentScan` conserva los filtros de Boot y excluye los paquetes de `tariffs` y `audit` del escaneo general.

**Método**. `main(String[] args)` delega los argumentos a `SpringApplication.run`. Devuelve `void` y el fallo de inicialización se propaga por Boot. Por ejemplo, el argumento de perfil habilita el catálogo mediante su configuración dedicada.

**Trazabilidad**. [application-startup](../../../../openspec/specs/application-startup/spec.md), ADR-002/007 y [DefaultStartupTests](../../../../src/test/java/io/github/alejorom/demandflow/DefaultStartupTests.java), `persistenceRequiresDeliberateActivation`.

## CatalogPersistenceConfiguration

[CatalogPersistenceConfiguration](../../../../src/main/java/io/github/alejorom/demandflow/config/CatalogPersistenceConfiguration.java). **Responsabilidad**. Clase de configuración que registra los componentes, entidades y repositorios del catálogo persistente.

**Atributos y anotaciones**. Sin campos. `@Configuration(proxyBeanMethods = false)` y `@Profile("persistence")` condicionan la configuración. `@ComponentScan`, `@EntityScan` y `@EnableJpaRepositories` indican los paquetes específicos.

**Método y ejemplo**. `catalogAuditClock()`, anotado con `@Bean`, devuelve `Clock.systemUTC()`. Spring inyecta ese reloj en el escritor de auditoría. El método carece de parámetros y excepciones declaradas.

**Trazabilidad**. [local-persistence](../../../../openspec/specs/local-persistence/spec.md), [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md), [DefaultStartupTests](../../../../src/test/java/io/github/alejorom/demandflow/DefaultStartupTests.java) y [CatalogPersistenceIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogPersistenceIT.java), `realMetamodelValidatesAndRuntimeSqlPersistsExactValuesWithoutReassignments`.

## PersistenceConfiguration

[PersistenceConfiguration](../../../../src/main/java/io/github/alejorom/demandflow/config/PersistenceConfiguration.java). **Responsabilidad**. Clase de paquete que valida propiedades obligatorias antes de inicializar conexiones. Depende de `Environment`.

**Atributos y anotaciones**. Sin campos. `@Configuration(proxyBeanMethods = false)` con `@Profile("persistence")`.

**Método y ejemplo**. `validatePersistenceProperties(Environment)` es un `@Bean` estático que devuelve un `BeanFactoryPostProcessor`. Spring lo ejecuta antes de inicializar beans normales. Un valor ausente o en blanco, una URL sin el prefijo JDBC PostgreSQL de loopback requerido o una URL con `user=` o `password=` producen `IncompletePersistenceConfiguration`. Una contraseña en blanco se reporta por nombre de propiedad.

**Trazabilidad**. [local-persistence](../../../../openspec/specs/local-persistence/spec.md), escenario «Falta de configuración requerida», ADR-003/007 y [PersistenceConfigurationTests](../../../../src/test/java/io/github/alejorom/demandflow/PersistenceConfigurationTests.java), `incompleteConfigurationFailsBeforeOpeningConnections`.

### IncompletePersistenceConfiguration

Excepción estática de la configuración. Su constructor recibe el nombre de propiedad `String`, lo añade al mensaje y conserva únicamente ese identificador. Extiende `IllegalStateException`.

## PersistenceFailureAnalyzer

[PersistenceFailureAnalyzer](../../../../src/main/java/io/github/alejorom/demandflow/config/PersistenceFailureAnalyzer.java). **Responsabilidad**. Adaptador de diagnóstico de Spring Boot que clasifica fallos de configuración, conexión, validación de esquema y migraciones.

**Configuración**. Sin campos. Extiende `AbstractFailureAnalyzer<Throwable>` y se registra en [spring.factories](../../../../src/main/resources/META-INF/spring.factories).

**Método y ejemplo**. `analyze(Throwable rootFailure, Throwable cause)` recorre hasta 32 causas y devuelve `FailureAnalysis` con una categoría segura y una acción genérica, o `null` si carece de clasificación. Por ejemplo, un SQLSTATE de conexión `08…` produce una categoría de conexión no disponible.

**Trazabilidad**. [local-persistence](../../../../openspec/specs/local-persistence/spec.md), requisito «Fallo controlado de la inicialización persistente», [JarFailuresIT](../../../../src/test/java/io/github/alejorom/demandflow/JarFailuresIT.java), `independentProcessesFailSpontaneouslyWithoutAvailabilityOrCredentialLeaks`.

## SafeWebExceptionHandler

[SafeWebExceptionHandler](../../../../src/main/java/io/github/alejorom/demandflow/config/SafeWebExceptionHandler.java). **Responsabilidad**. Clase de respaldo transversal para errores MVC inesperados.

**Atributos y anotaciones**. `LOG` escribe un mensaje fijo. `@ControllerAdvice` y `@ConditionalOnWebApplication` la registran en el contexto servlet.

**Método y ejemplo**. `unexpectedFailure(Exception failure)` devuelve el `ModelAndView` genérico con 500. Relanza denegaciones de acceso, implementaciones de `ErrorResponse` y excepciones con `@ResponseStatus`. Un fallo genérico muestra HTML sin datos de la causa.

**Trazabilidad**. ADR-007 y [WebSafetyTests](../../../../src/test/java/io/github/alejorom/demandflow/WebSafetyTests.java), `unexpectedExceptionsRenderConstantHtmlWithoutLeakingIntoLogs`.

## WebSecurityConfiguration

[WebSecurityConfiguration](../../../../src/main/java/io/github/alejorom/demandflow/config/WebSecurityConfiguration.java). **Responsabilidad**. Clase que configura la cadena de seguridad servlet. Su entrada es `HttpSecurity`, que Spring proporciona.

**Atributos y anotaciones**. Sin campos. `@Configuration(proxyBeanMethods = false)` y `@ConditionalOnWebApplication` acotan el registro. `@Bean` publica la cadena.

**Método y ejemplo**. `webSecurityFilterChain(HttpSecurity http) throws Exception` devuelve `SecurityFilterChain`. Mantiene CSRF y cabeceras, permite las solicitudes sin autenticación y deshabilita login, HTTP Basic y logout. Un POST sin token válido recibe 403 antes del controlador.

**Trazabilidad**. ADR-007, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), [WebSecurityTests](../../../../src/test/java/io/github/alejorom/demandflow/WebSecurityTests.java) y [WebSecurityPersistenceIT](../../../../src/test/java/io/github/alejorom/demandflow/WebSecurityPersistenceIT.java), `persistentModeHasNoGeneratedUserAndKeepsCsrfEnabled`.
