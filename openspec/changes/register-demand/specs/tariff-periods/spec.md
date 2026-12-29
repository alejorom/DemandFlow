# Spec Delta

## MODIFIED Requirements

### Requirement: Protección de ediciones concurrentes de períodos
El sistema MUST rechazar ediciones y cambios de estado con versión obsoleta sin sobrescritura ni fusión automática. El sistema MUST impedir modificar fechas si existe alguna demanda vinculada, activa o inactiva. Cada cambio efectivo MUST confirmarse atómicamente con su auditoría. Referencias: HU-001 y HU-003; RF-PER-001/002; RF-CON-001/002/003/005; ADR-004/006; D9.

#### Scenario: Edición de fechas sin demandas
- **WHEN** se editan fechas de un período sin demandas con versión vigente y se cumplen las reglas de intervalo
- **THEN** se guardan las fechas y el evento correspondiente en una sola transacción.

#### Scenario: Edición o cambio de estado obsoleto
- **WHEN** dos operaciones parten de la misma versión y una confirma antes que la otra
- **THEN** la segunda se rechaza sin sobrescribir la primera ni dejar un evento de cambio no confirmado y se solicita recargar o reintentar.

#### Scenario: Fechas protegidas por una demanda vinculada
- **WHEN** se intenta cambiar el inicio o el fin de una vigencia con alguna demanda asociada, activa o inactiva
- **THEN** se rechaza el cambio con un mensaje funcional y no se modifican fechas, demanda ni auditoría.

#### Scenario: Edición de etiqueta con demanda vinculada
- **WHEN** se cambia solo la etiqueta de una vigencia utilizada con versión vigente y datos válidos
- **THEN** se guarda la etiqueta con su auditoría y se conservan las fechas y el histórico económico.

#### Scenario: Carrera entre el primer registro y la edición de fechas
- **WHEN** una edición de fechas y el primer registro de demanda compiten por la misma vigencia
- **THEN** si confirma primero el alta, la edición detecta la demanda y se rechaza sin evento. Si confirma primero una edición válida, el alta evalúa la vigencia actualizada y puede guardarse si cumple las reglas de registro.

Los escenarios añadidos trazan la dependencia de HU-003 bajo RF-PER-001/002 y RF-CON-002/003/005. Fuentes: `docs/requirements/business-rules.md` y `docs/requirements/traceability-matrix.md`.
