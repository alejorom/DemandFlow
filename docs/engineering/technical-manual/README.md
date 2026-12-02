# Manual Técnico Evolutivo de DemandFlow

Este manual explica cómo funciona la aplicación que acompaña a esta revisión del repositorio. La primera edición parte de `e499d497244a96bf8ef12f0fe56a1c32f118a92c`, que integra el arranque local, la persistencia y el catálogo de períodos y tarifas con auditoría transaccional.

## Por dónde empezar

1. [Arquitectura y estructura](arquitectura-y-estructura.md) para ubicar los paquetes y entender cómo Spring conecta sus componentes.
2. [Arranque y configuración](arranque-y-configuracion.md) para elegir el modo de ejecución y preparar el IDE.
3. [Presentación web](presentacion-web.md) y [catálogo de tarifas](modulos/tariffs.md) para seguir una solicitud real desde el formulario hasta PostgreSQL.
4. [Persistencia](persistencia.md), [auditoría](modulos/audit.md) y [seguridad](seguridad-y-limites-operativos.md) para entender el esquema, el rollback y los límites de operación.
5. [Pruebas y trazabilidad](pruebas-y-trazabilidad.md) y [referencia Java](referencia-java/README.md) para localizar símbolos y verificaciones.

## Vocabulario para el recorrido

- **Bean**. Objeto creado y administrado por Spring. Por ejemplo, el servicio que recibe un controlador.
- **Perfil**. Condición de configuración que Spring evalúa al arrancar. `persistence` habilita el catálogo.
- **DTO**. Objeto que transporta datos preparados para otra capa. `RateView` lleva a la vista el importe y la disponibilidad.
- **Entidad**. Clase que JPA vincula a una tabla. `HourlyRate` representa una fila de tarifa.
- **Transacción**. Límite dentro del cual el cambio y su auditoría se confirman o se revierten juntos.
- **Migración**. Script versionado que Flyway aplica para evolucionar el esquema.

## Alcance y fuentes

La implementación de negocio cubre el mantenimiento de vigencias y tarifas de HU-001 y HU-002, incluida la escritura de su auditoría. HU-003 a HU-008 quedan pendientes. El alcance entregado carece de registro o consulta de demandas, snapshots tarifarios, cálculo de importes, integración JIRA, filtros, totales y pantalla de auditoría.

Los [requisitos aprobados](../../requirements/functional-requirements.md) y sus [reglas complementarias](../../requirements/business-rules.md) definen el alcance funcional. La [arquitectura](../../architecture/architecture.md) y los [ADR](../../architecture-decisions/) recogen el diseño y sus decisiones. Las [especificaciones de OpenSpec](../../../openspec/specs/) reúnen los contratos y escenarios de cambio consolidados. Este manual describe cómo se materializa ese alcance en el código. Para operar el entorno, consulta la [guía de persistencia local](../local-persistence-guide.md). Para usar las pantallas, consulta la [guía del catálogo](../../user-guide/manage-tariffs.md).

El [estándar de mantenimiento](../technical-manual-standard.md) define cómo actualizar el manual con cada cambio. Git y los archivos de OpenSpec conservan la evolución.
