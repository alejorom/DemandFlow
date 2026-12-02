# Arquitectura y estructura

DemandFlow se ejecuta como un monolito modular. Un proceso Java sirve HTML al navegador y, con el perfil `persistence`, se conecta a PostgreSQL. Los módulos son paquetes del mismo proceso. OpenSpec y Git forman parte del trabajo de ingeniería.

## Plataforma y organización

| Elemento | Uso en el repositorio |
| --- | --- |
| Java 21, Spring Boot 4.1.2 y Maven Wrapper con Maven 3.9.11 | Construcción reproducible del JAR y arranque de la aplicación. [POM](../../../pom.xml) y [Wrapper](../../../.mvn/wrapper/maven-wrapper.properties). |
| Spring MVC, Thymeleaf, Bean Validation y Bootstrap CSS 5.3.8 local | Peticiones HTTP, formularios, vistas en servidor y estilos. [Plantillas](../../../src/main/resources/templates/) y [CSS local](../../../src/main/resources/static/vendor/bootstrap/5.3.8/). |
| Spring Security 7.1.3 | Cadena de filtros, protección CSRF y cabeceras. Consulta [seguridad](seguridad-y-limites-operativos.md). |
| Spring Data JPA, Hibernate, Flyway y PostgreSQL `17.12-trixie` | Repositorios, mapeo de entidades, evolución del esquema y motor local. [Compose](../../../compose.yaml) y [persistencia](persistencia.md). |
| JUnit Jupiter, Spring Boot Test, Spring Security Test y Testcontainers | Verificaciones desde dominio hasta HTTP y PostgreSQL real. Consulta [pruebas](pruebas-y-trazabilidad.md). |

El paquete base es `io.github.alejorom.demandflow`. `DemandFlowApplication` arranca el contexto. `config` reúne configuración y diagnósticos transversales. En `tariffs`, `web` adapta HTTP, `application` coordina casos de uso, `domain` aplica invariantes y `persistence` ofrece acceso a los datos. En `audit`, `application` obtiene las diferencias y `persistence` inserta los eventos. `src/main/resources` contiene configuración, plantillas, CSS, registro del analizador de arranque y migraciones. `src/test` contiene casos, auxiliares y fixtures.

## Diagrama de ejecución

Los componentes dentro del perfil se registran al habilitar `persistence`. Flyway actúa durante el arranque. El navegador recibe HTML producido por Thymeleaf y carga CSS local.

```mermaid
flowchart LR
    B["Navegador local"]
    subgraph APP["Proceso Spring Boot"]
        W["Spring Security"]
        subgraph P["Componentes del catálogo con persistence"]
            C["Spring MVC: controladores del catálogo"]
            V["Thymeleaf: vistas del catálogo"]
            S["Servicios de tariffs"]
            J["Repositorios JPA / Hibernate"]
            A["CatalogAuditWriter / CatalogAuditInsert"]
            F["Flyway al arrancar"]
            C --> V
            C --> S
            S --> J
            S --> A
        end
        W --> C
    end
    B --> W
    V -->|HTML| B
    J -->|demandflow_app| D[("PostgreSQL")]
    A -->|misma transacción JPA| D
    F -->|demandflow_migrator| D
```

## Cómo llegan las dependencias al código

El constructor de `PeriodController` recibe `TariffPeriodService` y `CatalogFailureTranslator`. Spring detecta `@Controller`, encuentra los servicios registrados y los pasa al constructor. Esto deja las dependencias visibles y permite probar el controlador con sustitutos. En otro punto, `CatalogPersistenceConfiguration` usa `@Bean` para producir un `Clock` UTC. Spring inyecta esa instancia en `CatalogAuditWriter`, mientras que `AuditWriterTests` puede construir el escritor con un reloj fijo y comprobar un instante exacto.

La edición de un período concreta esas relaciones. Las flechas muestran dependencias de código, mientras que las claves foráneas se describen en el [ER físico](persistencia.md#relaciones-físicas).

```mermaid
classDiagram
    PeriodController ..> TariffPeriodService
    PeriodController ..> CatalogFailureTranslator
    TariffPeriodService ..> TariffPeriodRepository
    TariffPeriodService ..> TariffPeriod
    TariffPeriodRepository ..> TariffPeriod
    TariffPeriodService ..> CatalogAuditWriter
    CatalogAuditWriter ..> CatalogAuditInsert
    CatalogAuditWriter ..> CatalogAuditEvent
    CatalogAuditInsert ..> CatalogAuditEvent
```

Consulta las fichas de [arranque y configuración](referencia-java/configuracion.md), [servicios](referencia-java/tariffs-application.md), [web](referencia-java/tariffs-web.md) y [auditoría](referencia-java/audit.md). El [documento de arquitectura](../../architecture/architecture.md) y los [ADR](../../architecture-decisions/) explican las decisiones aprobadas.
