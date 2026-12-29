# Proposal

## Why

El catálogo de vigencias y tarifas ya permite mantener los valores COP/h. HU-003 incorpora el alta manual de demandas para calcular y conservar el importe de cada requerimiento JIRA con la tarifa aplicada en el momento del registro.

## What Changes

- Registrar ID JIRA, tipo, vigencia elegida explícitamente, horas estimadas y horas contratadas. Normalizar la clave, derivar el proyecto y rechazar duplicados globales, incluso si la demanda existente está inactiva (RN-002/009/011/012/022/030–033, RF-JIRA-001..006 y RF-MON-002/004/005).
- Resolver al guardar la tarifa por tipo y vigencia, con ambos registros activos y protección frente a cambios concurrentes. Guardar la referencia, el snapshot COP/h y el importe calculado conforme a RF-MON-001..005. Los cambios de catálogo preservan el histórico (RN-005/006/027/029/041, RF-TAR-001/003/004 y RF-CON-002/005).
- Confirmar el alta junto con su auditoría de creación en la misma transacción (ADR-006 y RF-CON-003/005). Con la primera demanda vinculada, activar la protección de fechas de la vigencia ya aprobada en RF-PER-001/002. Se preservan la duración flexible y la exclusión inclusiva de períodos (RN-001/010/040, RF-PER-004 y RF-CON-004).
- Alcance exclusivo de HU-003 y sus dependencias de integridad. Quedan fuera la edición, desactivación y restauración de demandas, la consulta de auditoría, los listados, filtros y totales de HU-004 a HU-008, así como la integración con JIRA, importación y exportación.

## Capabilities

### New Capabilities

- `demand-registration` — alta web, identidad JIRA, resolución tarifaria, persistencia económica y auditoría de creación.

### Modified Capabilities

- `tariff-periods` — impedir el cambio de fechas de una vigencia desde que tenga cualquier demanda vinculada, incluso inactiva. Se conserva la edición válida de etiqueta y el manejo existente de estado.

## Impact

- Dependencias funcionales: tipos fijos Soporte y Feature, vigencias de selección explícita y tarifa única por combinación. Fuentes: `docs/requirements/functional-requirements.md`, `docs/requirements/business-rules.md`, `docs/requirements/traceability-matrix.md`, `openspec/specs/hourly-rates/spec.md` y `openspec/specs/tariff-periods/spec.md`.
- Dependencias técnicas: módulos `demands`, `tariffs` y `audit`, formularios MVC con perfil `persistence`, migración Flyway aditiva y transacciones Spring/PostgreSQL. Se aplican los contratos de `openspec/specs/application-startup/spec.md`, `openspec/specs/local-persistence/spec.md` y `openspec/specs/catalog-audit/spec.md`. Los riesgos principales son colisiones JIRA, cambios concurrentes del catálogo, redondeo indebido de entradas y persistencia parcial. [Diseño y verificaciones previstas](design.md).
- Manual Técnico Evolutivo: actualizar índice, arquitectura y estructura, arranque y configuración, presentación web, persistencia, seguridad y límites operativos, pruebas y trazabilidad, fichas de `tariffs` y `audit`, e incorporar el capítulo y las fichas Java de `demands` bajo `docs/engineering/technical-manual/`. Ajustar los diagramas afectados a los flujos y al esquema implementados. [Tareas de actualización y comprobación](tasks.md). Estándar: `docs/engineering/technical-manual-standard.md`.
- La línea base aprobada determina el comportamiento funcional. Las rutas HTTP, el esquema físico y el formato del evento son decisiones técnicas propuestas para revisión. La aprobación de los artefactos y la autorización expresa de implementación se rigen por `docs/architecture-decisions/ADR-008-openspec-agents.md`.
