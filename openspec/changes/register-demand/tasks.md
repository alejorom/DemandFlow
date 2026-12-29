# Tasks

La ejecución de estas tareas requiere revisión y aprobación humana de la propuesta, el diseño y los deltas, además de autorización expresa para implementar conforme a `docs/architecture-decisions/ADR-008-openspec-agents.md`. Las pruebas deben usar infraestructura aislada. Las referencias DR corresponden al [delta de registro](specs/demand-registration/spec.md) y D1–D5 al [diseño](design.md). Aplicar `docs/engineering/technical-manual-standard.md` y `docs/engineering/testing-strategy.md`.

## 1. Esquema y perfil de persistencia

- [x] 1.1 Agregar la migración posterior a V3 con tablas de demanda y auditoría, FK coherente con tipo y vigencia, índice para vigencias usadas, unicidad global de JIRA, restricciones monetarias y privilegios mínimos. Verificar el DDL y los permisos con el rol de aplicación en PostgreSQL, incluidos JIRA no canónicos, referencias incompatibles y escrituras de auditoría prohibidas (DR-02/03/05/06/07, D1/D3/D4).
- [x] 1.2 Integrar componentes, entidades y repositorios de altas bajo `persistence`. Comprobar validación del esquema con el perfil habilitado y arranque predeterminado sin infraestructura ni rutas persistentes (DR-08, D5).
- [x] 1.3 Verificar migración desde cero y desde V3 con catálogo y auditoría existentes, segunda ejecución inerte, historial/checksums preservados y fallo atómico en entorno aislado. Adaptar el alcance de `src/test/java/io/github/alejorom/demandflow/MigrationEvolutionIT.java` y mantener los fixtures V4 aislados de la migración productiva (D1/D4).
- [x] 1.4 Actualizar `docs/engineering/technical-manual/persistencia.md` y `docs/engineering/technical-manual/arranque-y-configuracion.md`. Cotejar tablas, restricciones, roles, orden Flyway, perfiles, diagramas y casos de migración con el DDL y el arranque reales.

## 2. Identidad y economía de la demanda

- [ ] 2.1 Crear el modelo de alta y validar clave, proyecto derivado y unicidad previa con búsqueda global. Probar unitariamente normalización, ceros iniciales, sufijo positivo, sintaxis, longitud 50/51 y proyecto no editable desde el formulario. Verificar vía persistencia que la clave de una demanda inactiva preparada como fixture sigue reservada (DR-01/02/03, D1).
- [ ] 2.2 Validar los dos campos de horas antes de persistir y calcular con el snapshot de tarifa. Probar cero, entradas negativas, nulas, HH:MM, sobreescala con ceros, límites de precisión, máximo producto, empate HALF_UP y ausencia de efecto de las horas estimadas sobre el importe (DR-05/06, D3).
- [ ] 2.3 Incorporar `docs/engineering/technical-manual/modulos/demands.md` y sus fichas en `docs/engineering/technical-manual/referencia-java/`, según `docs/engineering/technical-manual/referencia-java/plantilla-clase.md`. Contrastar invariantes, símbolos y relaciones con el modelo Java, el DDL y las pruebas.

## 3. Integración con el catálogo

- [ ] 3.1 Resolver la tarifa por tipo y vigencia explícita después de adquirir el bloqueo compartido por los comandos de catálogo. Probar tarifa ausente, tarifa inactiva, vigencia inactiva, selección fuera del intervalo de calendario y valor corregido antes del alta (DR-04/06, D2).
- [ ] 3.2 Incorporar la comprobación de demandas vinculadas al cambiar fechas bajo el bloqueo de vigencia. Probar rechazo con demanda activa e inactiva, edición de etiqueta permitida, edición de fechas sin demandas y ausencia de evento de catálogo en el rechazo. Verificar que la exclusión inclusiva y las transiciones mantienen su contrato ([delta de vigencias](specs/tariff-periods/spec.md), D2).
- [ ] 3.3 Actualizar `docs/engineering/technical-manual/modulos/tariffs.md`, `docs/engineering/technical-manual/referencia-java/tariffs-application.md` y `docs/engineering/technical-manual/referencia-java/tariffs-persistence.md`. Cotejar consultas, orden de bloqueo y regla de fechas con los símbolos y escenarios nuevos.

## 4. Alta y auditoría transaccionales

- [ ] 4.1 Implementar la transacción de alta con snapshot, escritura de demanda y evento CREATE de solo adición. Probar contenido de ambos registros, UTC, origen LOCAL_USER, estado anterior ausente y exactitud del estado posterior consultando desde una conexión independiente (DR-01/06/07, D3/D4).
- [ ] 4.2 Traducir duplicado, indisponibilidad, conflicto concurrente y fallos de persistencia fuera de la transacción. Inducir fallos de escritura y confirmación y verificar reversión de demanda y auditoría, sin respuesta prematura de éxito (DR-03/04/07, D4).
- [ ] 4.3 Probar carreras con transacciones independientes y coordinación determinista. Ejercitar dos altas que alcancen la restricción JIRA, corrección o cambios de estado frente al alta, y alta frente a edición de fechas en ambos órdenes. Demostrar preservación de importes tras cambios de catálogo y ausencia de auditorías huérfanas (DR-03/04/06/07, delta de vigencias, D2/D4).
- [ ] 4.4 Actualizar `docs/engineering/technical-manual/modulos/audit.md` y `docs/engineering/technical-manual/referencia-java/audit.md`. Cotejar evento, origen, permisos y diagrama de secuencia con el escritor, el DDL y los casos de rollback.

## 5. Interfaz web y seguridad

- [ ] 5.1 Incorporar el formulario de alta con tipos fijos, vigencia seleccionada explícitamente y confirmación Post/Redirect/Get. Probar con MVC y el flujo persistente los campos obligatorios, el envío válido, una selección obsoleta y los errores de validación y de negocio (DR-01/04/08, D5).
- [ ] 5.2 Verificar CSRF, escape de valores, validación sin depender del cliente, exclusión de valores derivados del binding, cabeceras y mensajes sin SQL ni trazas. Comprobar el funcionamiento con la CSP vigente y sin publicar nuevas rutas fuera del entorno aprobado (DR-01/07/08, D4/D5).
- [ ] 5.3 Actualizar `docs/engineering/technical-manual/presentacion-web.md` y `docs/engineering/technical-manual/seguridad-y-limites-operativos.md`. Contrastar rutas, métodos, campos, errores, confirmación y controles con el controlador, las plantillas y las pruebas MVC.

## 6. Verificación integral y del Manual Técnico Evolutivo

- [ ] 6.1 Ejecutar Maven Wrapper para pruebas unitarias/MVC y el perfil `persistence-it` para integración aislada. Contrastar todos los escenarios DR-01..08 y de vigencias con pruebas y resultados; ejecutar regresiones del catálogo, arranque y auditoría. Registrar comandos y resultados, límites y pruebas no ejecutadas en la evidencia del cambio.
- [ ] 6.2 Actualizar `docs/engineering/technical-manual/README.md`, `docs/engineering/technical-manual/arquitectura-y-estructura.md`, `docs/engineering/technical-manual/referencia-java/README.md` y `docs/engineering/technical-manual/pruebas-y-trazabilidad.md`. Verificar en el diff conjunto las rutas, los enlaces, los símbolos, las tablas y los diagramas frente a la implementación, así como la distinción entre evidencia histórica y ejecuciones del incremento.
- [ ] 6.3 Revisar los cambios y la trazabilidad con `docs/requirements/traceability-matrix.md`. Comprobar alcance HU-003, contratos existentes, documentación y validación estricta de OpenSpec. Registrar para revisión las referencias canónicas que describen la integración con demandas como posterior, manteniendo la gobernanza de ADR-008.
