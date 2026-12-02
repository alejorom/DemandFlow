# Estándar de mantenimiento del Manual Técnico Evolutivo

Este estándar organiza el mantenimiento del [manual](technical-manual/README.md) en el ciclo SDD/OpenSpec. Aplica las aprobaciones, la trazabilidad y la revisión acumulativa de [ADR-008](../architecture-decisions/ADR-008-openspec-agents.md). El manual describe el código vigente de la revisión en la que se lee. Los requisitos aprobados, los ADR y los contratos de OpenSpec conservan su autoridad. Las instrucciones de operación y de uso mantienen sus propias guías.

## En cada cambio

1. **Evaluar el impacto al planificar.** En `proposal.md`, identificar capítulos, fichas o diagramas posiblemente afectados por cambios en rutas, contratos, configuración, persistencia, seguridad, comportamiento o pruebas. Si el impacto es nulo, explicarlo brevemente.
2. **Planificar el trabajo aplicable.** En `tasks.md`, indicar las rutas afectadas, el comportamiento concreto y cómo verificarlo. Referenciar el estándar y los documentos del repositorio con rutas textuales relativas a la raíz, de acuerdo con [OpenSpec](../../openspec/config.yaml). Vincular los escenarios y decisiones aplicables.
3. **Actualizar a partir del resultado implementado.** Tras la aprobación requerida por ADR-008 y una vez disponible el comportamiento, cotejar código, recursos, migraciones y pruebas. Mantener las secciones que sigan vigentes, ajustar las afectadas y añadir las necesarias. Aplicar la [plantilla Java](technical-manual/referencia-java/plantilla-clase.md). Si aparece una contradicción con una fuente aprobada, detener la parte afectada y solicitar resolución humana conforme a ADR-008.
4. **Verificar antes del cierre.** Revisar el diff conjunto. Comprobar que los símbolos, rutas, tablas, transacciones y diagramas coincidan con el código y que las referencias documentales se resuelvan. Distinguir casos de prueba existentes, ejecuciones del cambio y evidencia histórica. Registrar las verificaciones y límites en la evidencia del cambio cuando exista.
5. **Versionar con el incremento.** Incluir las actualizaciones aplicables en la misma revisión Git que el código y sus pruebas. Conservar un responsable de escritura por cambio o rama. Git y los cambios archivados preservan el historial. La finalización de tareas queda sujeta a las aprobaciones del proceso.

Una tarea verificable puede indicar: «Actualizar `docs/engineering/technical-manual/presentacion-web.md` y la ficha del controlador. Contrastar el método HTTP, los campos y la respuesta con el escenario OpenSpec y el caso MVC identificado». El ejemplo se adapta al alcance real del cambio.

## Criterios de revisión editorial

- Escribir explicaciones en español y conservar en inglés los identificadores de la implementación.
- Dar al lector un recorrido verificable y explicar cada concepto en su primer uso. Citar nombres reales y usar datos ficticios.
- Vincular requisitos y ADR en su ubicación original. Mantener procedimientos en su guía y evidencia en su cambio.
- Mantener los diagramas Mermaid junto a su explicación y cubrir solo los vínculos de ejecución, de tipos, de secuencia o de datos que se observan en el código o DDL.
- Usar enlaces relativos portables, mantener encabezados estables para tipos y revisar los enlaces afectados por cualquier traslado.
- Aplicar solo al alcance implementado afirmaciones de disponibilidad, resultado o cobertura. Identificar el estado de las verificaciones con precisión.
