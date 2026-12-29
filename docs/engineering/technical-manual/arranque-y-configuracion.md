# Arranque y configuración

[`DemandFlowApplication.main(String[])`](../../../src/main/java/io/github/alejorom/demandflow/DemandFlowApplication.java) delega a `SpringApplication.run`. Spring carga propiedades, construye el contexto y arranca el servidor web. La clase excluye la autoconfiguración del usuario predeterminado de Spring Security y filtra `tariffs`, `audit` y `demands` de su escaneo general. [`CatalogPersistenceConfiguration`](../../../src/main/java/io/github/alejorom/demandflow/config/CatalogPersistenceConfiguration.java) incorpora esos paquetes, entidades (`tariffs.domain`, `audit.persistence`, `demands.domain`) y repositorios (`tariffs.persistence`, `audit.persistence`, `demands.persistence`) al activar `persistence`.

| Modo | Qué sucede |
| --- | --- |
| Spring predeterminado | [`application.properties`](../../../src/main/resources/application.properties) configura loopback y errores saneados. El documento condicionado por `!persistence` deshabilita las autoconfiguraciones de JDBC, Hibernate y Flyway y los repositorios JPA. El servidor puede arrancar sin credenciales ni PostgreSQL, y ni las rutas ni los beans de `tariffs`, `audit` o `demands` están disponibles. |
| Spring `persistence` | [`application-persistence.properties`](../../../src/main/resources/application-persistence.properties) importa el `configtree`, configura JDBC y Flyway y habilita los módulos persistentes (`tariffs`, `audit`, `demands`). El arranque aplica migraciones pendientes (`V1–V4`) y Hibernate valida el esquema. Un error de configuración, conexión o esquema detiene el arranque. |
| Maven `persistence-it` | Solicita las pruebas de integración con Failsafe (incluidas `CatalogPersistenceIT`, `DemandPersistenceIT`, `DemandSchemaIT`, `MigrationEvolutionIT` y `SchemaValidationIT`). Los casos de prueba activan o controlan los perfiles de sus propios contextos y procesos. |

## Ejecutar desde el IDE

1. Abre el repositorio como proyecto Maven con JDK 21 y selecciona `io.github.alejorom.demandflow.DemandFlowApplication` como clase principal. Usa la raíz del repositorio como directorio de trabajo.
2. Para el modo predeterminado, ejecuta la clase principal sin argumentos de perfil. La dirección base predeterminada es `http://127.0.0.1:8080`. La raíz puede responder 404.
3. Para el catálogo, sigue primero la [guía de persistencia local](../local-persistence-guide.md#activación-explícita-y-evolución-técnica). En la configuración del IDE añade el argumento `--spring.profiles.active=persistence` y las variables `DEMANDFLOW_DB_PORT` y `DEMANDFLOW_SECRETS_DIR` que correspondan. La ruta de secretos apunta al directorio que contiene `spring/`. Java recibe variables de su proceso y lee archivos del anfitrión mediante `configtree`. El archivo `.env` configura Compose.
4. Con el arranque persistente completo, abre `/tariffs/periods` o `/tariffs/rates` bajo la dirección local. Para usar el JAR desde terminal, sigue la [construcción y arranque del README](../../../README.md#construcción-y-arranque-local).

El [archivo de ejemplo](../../../.env.example) muestra las variables sin secretos. `PersistenceConfiguration` comprueba propiedades y `PersistenceFailureAnalyzer` traduce causas de arranque a categorías. Véase [la ficha de configuración](referencia-java/configuracion.md) y [las capacidades de arranque y persistencia](pruebas-y-trazabilidad.md#ejemplos-de-trazabilidad).
