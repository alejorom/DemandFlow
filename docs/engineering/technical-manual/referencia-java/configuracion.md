# Arranque y configuración Java

Paquetes `io.github.alejorom.demandflow` y `io.github.alejorom.demandflow.config`. Véase [arranque y configuración](../arranque-y-configuracion.md).

## DemandFlowApplication

[DemandFlowApplication](../../../../src/main/java/io/github/alejorom/demandflow/DemandFlowApplication.java).

**Para empezar**. Al ejecutar el JAR, Java llama a `main`. Ese método entrega el control a Spring Boot, que prepara el servidor y los objetos de la aplicación. Los argumentos que configuras en el IDE llegan aquí como texto.

+**Responsabilidad**. Clase principal. Arranca Spring y deja que la configuración persistente decida cuándo registrar el catálogo.

**Atributos y anotaciones**. Sin estado de instancia. `@SpringBootApplication` excluye `UserDetailsServiceAutoConfiguration`. `@ComponentScan` conserva los filtros de Boot y excluye los paquetes de `tariffs` y `audit` del escaneo general.

**Método**. `main(String[] args)` delega los argumentos a `SpringApplication.run`. Devuelve `void` y el fallo de inicialización se propaga por Boot. Por ejemplo, el argumento de perfil habilita el catálogo mediante su configuración dedicada.

**Código del repositorio**.

```java
public static void main(String[] args) {
    SpringApplication.run(DemandFlowApplication.class, args);
}
```

`static` permite que Java llame al método sin crear una instancia de la clase. `DemandFlowApplication.class` indica a Spring Boot qué configuración inicial usar y `args` conserva, por ejemplo, el perfil que se pasó al iniciar.

**Trazabilidad**. [application-startup](../../../../openspec/specs/application-startup/spec.md), ADR-002/007.

**Escenario y prueba existente**. [Arranque sin infraestructura de persistencia](../../../../openspec/specs/application-startup/spec.md#scenario-arranque-sin-infraestructura-de-persistencia). [DefaultStartupTests](../../../../src/test/java/io/github/alejorom/demandflow/DefaultStartupTests.java), `persistenceRequiresDeliberateActivation`. Comprueba que el catálogo y la BD no se activan por la mera presencia de configuración externa.

## CatalogPersistenceConfiguration

[CatalogPersistenceConfiguration](../../../../src/main/java/io/github/alejorom/demandflow/config/CatalogPersistenceConfiguration.java).

**Para empezar**. Un perfil es un interruptor de arranque. Activar `persistence` permite que Spring encuentre las piezas del catálogo y prepare el reloj que usará la auditoría.

+**Responsabilidad**. Clase de configuración que registra los componentes, entidades y repositorios del catálogo persistente.

**Atributos y anotaciones**. Sin campos. `@Configuration(proxyBeanMethods = false)` y `@Profile("persistence")` condicionan la configuración. `@ComponentScan`, `@EntityScan` y `@EnableJpaRepositories` indican los paquetes específicos.

**Método y ejemplo**. `catalogAuditClock()`, anotado con `@Bean`, devuelve `Clock.systemUTC()`. Spring inyecta ese reloj en el escritor de auditoría. El método carece de parámetros y excepciones declaradas.

**Código del repositorio**.

```java
@Bean
Clock catalogAuditClock() {
    return Clock.systemUTC();
}
```

`@Bean` dice a Spring que administre el objeto devuelto. El escritor recibe ese `Clock` por constructor. En sus pruebas se puede pasar un reloj fijo y comprobar la fecha sin depender de la hora real.

**Trazabilidad**. [local-persistence](../../../../openspec/specs/local-persistence/spec.md), [catalog-audit](../../../../openspec/specs/catalog-audit/spec.md), [DefaultStartupTests](../../../../src/test/java/io/github/alejorom/demandflow/DefaultStartupTests.java) y [CatalogPersistenceIT](../../../../src/test/java/io/github/alejorom/demandflow/CatalogPersistenceIT.java), `realMetamodelValidatesAndRuntimeSqlPersistsExactValuesWithoutReassignments`.

**Escenario y prueba existente**. [Arranque con infraestructura válida](../../../../openspec/specs/local-persistence/spec.md#scenario-arranque-con-infraestructura-válida). [JarStartupIT](../../../../src/test/java/io/github/alejorom/demandflow/JarStartupIT.java), `packagedApplicationInitializesPersistenceBeforeAvailabilityAndPreservesV1`. Comprueba el arranque del JAR y la disponibilidad tras inicializar la persistencia.

## PersistenceConfiguration

[PersistenceConfiguration](../../../../src/main/java/io/github/alejorom/demandflow/config/PersistenceConfiguration.java).

**Para empezar**. Si se activa la persistencia con una contraseña vacía, conviene detenerse antes de abrir una conexión. Esta clase revisa primero que las propiedades necesarias estén presentes y que las URL tengan la forma esperada.

+**Responsabilidad**. Clase de paquete que valida propiedades obligatorias antes de inicializar conexiones. Depende de `Environment`.

**Atributos y anotaciones**. Sin campos. `@Configuration(proxyBeanMethods = false)` con `@Profile("persistence")`.

**Método y ejemplo**. `validatePersistenceProperties(Environment)` es un `@Bean` estático que devuelve un `BeanFactoryPostProcessor`. Spring lo ejecuta antes de inicializar beans normales. Un valor ausente o en blanco, una URL sin el prefijo JDBC PostgreSQL de loopback requerido o una URL con `user=` o `password=` producen `IncompletePersistenceConfiguration`. Una contraseña en blanco se reporta por nombre de propiedad.

**Trazabilidad**. [local-persistence](../../../../openspec/specs/local-persistence/spec.md), escenario «Falta de configuración requerida», ADR-003/007.

**Escenario y prueba existente**. [Falta de configuración requerida](../../../../openspec/specs/local-persistence/spec.md#scenario-falta-de-configuración-requerida). [PersistenceConfigurationTests](../../../../src/test/java/io/github/alejorom/demandflow/PersistenceConfigurationTests.java), `incompleteConfigurationFailsBeforeOpeningConnections`. Comprueba que las propiedades incompletas impiden intentar conexiones.

### IncompletePersistenceConfiguration

Excepción estática de la configuración. Su constructor recibe el nombre de propiedad `String`, lo añade al mensaje y conserva únicamente ese identificador. Extiende `IllegalStateException`.

## PersistenceFailureAnalyzer

[PersistenceFailureAnalyzer](../../../../src/main/java/io/github/alejorom/demandflow/config/PersistenceFailureAnalyzer.java).

**Para empezar**. Un fallo de arranque suele estar envuelto en varias excepciones. El analizador sigue esa cadena para mostrar una categoría útil, como configuración incompleta o conexión rechazada.

+**Responsabilidad**. Adaptador de diagnóstico de Spring Boot que clasifica fallos de configuración, conexión, validación de esquema y migraciones.

**Configuración**. Sin campos. Extiende `AbstractFailureAnalyzer<Throwable>` y se registra en [spring.factories](../../../../src/main/resources/META-INF/spring.factories).

**Método y ejemplo**. `analyze(Throwable rootFailure, Throwable cause)` recorre hasta 32 causas y devuelve `FailureAnalysis` con una categoría segura y una acción genérica, o `null` si carece de clasificación. Por ejemplo, un SQLSTATE de conexión `08…` produce una categoría de conexión no disponible.

**Trazabilidad**. [local-persistence](../../../../openspec/specs/local-persistence/spec.md), requisito «Fallo controlado de la inicialización persistente», [JarFailuresIT](../../../../src/test/java/io/github/alejorom/demandflow/JarFailuresIT.java).

**Escenario y prueba existente**. [Base no disponible o acceso rechazado](../../../../openspec/specs/local-persistence/spec.md#scenario-base-no-disponible-o-acceso-rechazado). [JarFailuresIT](../../../../src/test/java/io/github/alejorom/demandflow/JarFailuresIT.java), `independentProcessesFailSpontaneouslyWithoutAvailabilityOrCredentialLeaks`. Comprueba procesos fallidos y ausencia de filtraciones en esas salidas.

## SafeWebExceptionHandler

[SafeWebExceptionHandler](../../../../src/main/java/io/github/alejorom/demandflow/config/SafeWebExceptionHandler.java).

**Para empezar**. Si ocurre un error inesperado al atender una página, el navegador recibe una página genérica. Una denegación de acceso sigue el recorrido de seguridad correspondiente.

+**Responsabilidad**. Clase de respaldo transversal para errores MVC inesperados.

**Atributos y anotaciones**. `LOG` escribe un mensaje fijo. `@ControllerAdvice` y `@ConditionalOnWebApplication` la registran en el contexto servlet.

**Método y ejemplo**. `unexpectedFailure(Exception failure)` devuelve el `ModelAndView` genérico con 500. Relanza denegaciones de acceso, implementaciones de `ErrorResponse` y excepciones con `@ResponseStatus`. Un fallo genérico muestra HTML sin datos de la causa.

**Trazabilidad**. ADR-007.

**Prueba existente**. [WebSafetyTests](../../../../src/test/java/io/github/alejorom/demandflow/WebSafetyTests.java), `unexpectedExceptionsRenderConstantHtmlWithoutLeakingIntoLogs`. Verifica el respaldo genérico 500. La referencia de este control transversal es [ADR-007](../../../architecture-decisions/ADR-007-security-baseline.md).

## WebSecurityConfiguration

[WebSecurityConfiguration](../../../../src/main/java/io/github/alejorom/demandflow/config/WebSecurityConfiguration.java).

**Para empezar**. La cadena de filtros recibe una petición antes de que llegue al controlador. En un formulario de escritura, Spring usa el token CSRF para comprobar que la petición lleva el valor esperado.

+**Responsabilidad**. Clase que configura la cadena de seguridad servlet. Su entrada es `HttpSecurity`, que Spring proporciona.

**Atributos y anotaciones**. Sin campos. `@Configuration(proxyBeanMethods = false)` y `@ConditionalOnWebApplication` acotan el registro. `@Bean` publica la cadena.

**Método y ejemplo**. `webSecurityFilterChain(HttpSecurity http) throws Exception` devuelve `SecurityFilterChain`. Mantiene CSRF y cabeceras, permite las solicitudes sin autenticación y deshabilita login, HTTP Basic y logout. Un POST sin token válido recibe 403 antes del controlador.

**Trazabilidad**. ADR-007, [tariff-periods](../../../../openspec/specs/tariff-periods/spec.md), [hourly-rates](../../../../openspec/specs/hourly-rates/spec.md), [WebSecurityTests](../../../../src/test/java/io/github/alejorom/demandflow/WebSecurityTests.java) y [WebSecurityPersistenceIT](../../../../src/test/java/io/github/alejorom/demandflow/WebSecurityPersistenceIT.java), `persistentModeHasNoGeneratedUserAndKeepsCsrfEnabled`.

**Escenario y prueba existente**. [Escritura sin token CSRF válido](../../../../openspec/specs/tariff-periods/spec.md#scenario-escritura-sin-token-csrf-válido). [PeriodMvcTests](../../../../src/test/java/io/github/alejorom/demandflow/PeriodMvcTests.java), `everyPostRequiresValidCsrf`. Ejercita los POST de períodos con tokens válidos, ausentes e inválidos.
