# Spec Delta

## Purpose

Registrar manualmente una demanda identificada por su clave JIRA y conservar el cálculo económico aplicado y su auditoría de creación.

## ADDED Requirements

### Requirement: Alta manual de demanda
**DR-01.** El sistema MUST exigir clave JIRA, tipo Soporte o Feature, vigencia explícita, horas estimadas y horas contratadas. El servidor MUST derivar proyecto, tarifa aplicada e importe a partir de datos validados. Trazabilidad de este requisito y sus escenarios: HU-003, RN-005/011/022/029/030/033, RF-JIRA-001, RF-MON-003/004, RF-TAR-003 y ADR-005. Matriz: `docs/requirements/traceability-matrix.md`.

#### Scenario: Registro manual exitoso
- **WHEN** el usuario envía los cinco campos válidos para una combinación elegible y la clave está libre
- **THEN** se confirma el registro de la demanda activa y se informa el éxito al usuario después de confirmar la transacción.

#### Scenario: Datos faltantes o tipo inválido
- **WHEN** falta un dato obligatorio, se envía un tipo fuera del catálogo o se indica una vigencia inexistente
- **THEN** se informa el error de validación y quedan sin crear la demanda y su evento.

#### Scenario: Valores derivados enviados desde el navegador
- **WHEN** el envío incluye un proyecto, un importe o una tarifa aplicada propuestos por el cliente
- **THEN** esos valores carecen de efecto en los datos persistidos y se aplican las reglas del servidor.

### Requirement: Normalización y validación de clave JIRA
**DR-02.** El sistema MUST quitar espacios externos, convertir a mayúsculas y validar una clave de hasta 50 caracteres con patrón `^[A-Z][A-Z0-9_]*-[0-9]+$` y sufijo con algún dígito distinto de cero. MUST preservar ceros iniciales y derivar el proyecto del prefijo. Trazabilidad de este requisito y sus escenarios: HU-003, RN-031 y RF-JIRA-001/003/004/005. Fuentes: `docs/requirements/business-rules.md` y `docs/requirements/traceability-matrix.md`.

#### Scenario: Normalización y preservación de ceros
- **WHEN** se registra ` core_ops2-0007 `
- **THEN** se guarda `CORE_OPS2-0007` y el proyecto se deriva como `CORE_OPS2`. La clave `CORE_OPS2-7` se considera distinta.

#### Scenario: Límites y sintaxis de clave
- **WHEN** se envía una clave que supera 50 caracteres normalizados, empieza por un carácter ajeno a A–Z, contiene espacios internos o guiones adicionales, o tiene un sufijo vacío, no numérico o compuesto solo por ceros
- **THEN** se rechaza el alta con un error de clave. Una clave válida de exactamente 50 caracteres se admite.

### Requirement: Unicidad global de clave JIRA
**DR-03.** El sistema MUST verificar unicidad de la clave normalizada antes de insertar y reforzarla en PostgreSQL para todas las demandas. Una colisión concurrente MUST producir un error funcional seguro. Trazabilidad de este requisito y sus escenarios: HU-003, RN-002/009/032, RF-JIRA-002/006 y RF-CON-005. Matriz: `docs/requirements/traceability-matrix.md`.

#### Scenario: Clave reservada por una demanda activa o inactiva
- **WHEN** una demanda existente tiene `CORE-0007` y se envía ` core-0007 `
- **THEN** el alta se rechaza por duplicado en ambos estados y el registro previo permanece intacto.

#### Scenario: Alta concurrente con la misma clave
- **WHEN** dos altas válidas con la misma clave normalizada superan la comprobación inicial e intentan confirmar
- **THEN** se confirma una sola demanda con su evento de creación y el segundo envío recibe un error funcional de duplicado.

### Requirement: Resolución protegida de tarifa y vigencia
**DR-04.** El sistema MUST validar al guardar la vigencia explícita y la tarifa única del tipo elegido. Ambas MUST estar activas y protegerse transaccionalmente hasta confirmar. Trazabilidad de este requisito y sus escenarios: HU-003, RN-001/003/004/011/029/041, RF-PER-004, RF-TAR-003/004 y RF-CON-002/005. Matriz: `docs/requirements/traceability-matrix.md`.

#### Scenario: Vigencia explícita de duración flexible
- **WHEN** el usuario elige una vigencia activa de duración flexible con una tarifa activa para el tipo indicado
- **THEN** el alta usa esa combinación explícita, incluso si la fecha de registro cae fuera de su intervalo.

#### Scenario: Combinación no disponible al guardar
- **WHEN** la tarifa no existe o está inactiva, o la vigencia está inactiva aunque su tarifa individual siga activa
- **THEN** el alta se rechaza, incluidas selecciones obsoletas del formulario, y quedan sin crear la demanda y su evento.

#### Scenario: Mutación del catálogo concurrente con el alta
- **WHEN** una corrección de tarifa o un cambio de estado de tarifa o vigencia se ejecuta a la vez que el registro
- **THEN** si confirma primero el catálogo, se usa su valor válido actualizado o se rechaza por indisponibilidad. Si confirma primero el alta, se conserva el snapshot que estaba vigente bajo su protección. Si ocurre un conflicto que impide completar la operación, se revierte el alta y se solicita reintentar.

### Requirement: Validación y cálculo decimal
**DR-05.** El sistema MUST validar horas obligatorias no negativas con escala máxima de dos decimales y límites de `NUMERIC(12,2)`. MUST usar tarifa positiva `NUMERIC(15,2)` y calcular el importe `NUMERIC(27,2)` multiplicando horas contratadas por tarifa aplicada en decimal exacto y redondeando una vez a dos decimales con `HALF_UP`. Trazabilidad: requisito y escenarios HU-003, RN-005/012/030/033, RF-MON-001..005. Matriz: `docs/requirements/traceability-matrix.md`.

#### Scenario: Cero horas contratadas
- **WHEN** se registran cero horas contratadas con horas estimadas válidas y tarifa elegible
- **THEN** se guarda un importe de `0.00` COP.

#### Scenario: Redondeo único y uso de horas contratadas
- **WHEN** se registran `10.00` horas estimadas y `0.50` contratadas con una tarifa de `100.01` COP/h
- **THEN** el producto exacto `50.005` se persiste como `50.01` COP.

#### Scenario: Límite decimal y entradas inválidas
- **WHEN** se informa una hora negativa, vacía, en formato HH:MM, con más de dos decimales incluso si el tercero es cero, o fuera del rango de `NUMERIC(12,2)`
- **THEN** se rechaza la entrada sin truncar ni redondear. El límite válido de `9999999999.99` horas admite cálculo con la tarifa máxima permitida.

### Requirement: Persistencia y estabilidad del snapshot tarifario
**DR-06.** El sistema MUST guardar tipo, vigencia, referencia tarifaria coherente con ambos, importe y copia del valor COP/h aplicado. Los cambios posteriores del catálogo MUST preservar ese snapshot y el importe ya persistidos. Trazabilidad de este requisito y sus escenarios: HU-003, RN-005/006/027/041, RF-TAR-001/003/004, RF-MON-003/005 y ADR-006. Matriz: `docs/requirements/traceability-matrix.md`.

#### Scenario: Corrección o desactivación posterior del catálogo
- **WHEN** una tarifa utilizada se corrige o se desactiva ella o su vigencia después de registrar una demanda
- **THEN** la referencia, el snapshot y el importe de la demanda anterior se conservan. Una nueva alta elegible posterior a la corrección aplica el valor actualizado.

#### Scenario: Referencia tarifaria incoherente
- **WHEN** se intenta guardar una demanda con una tarifa ajena al tipo o a la vigencia registrados
- **THEN** la persistencia rechaza la combinación incoherente.

### Requirement: Auditoría atómica de creación de demanda
**DR-07.** El sistema MUST confirmar demanda y evento de creación de solo adición en la misma transacción. El evento MUST identificar demanda, operación, instante UTC y origen `LOCAL_USER` sin identidad verificada, con estado anterior ausente y valores relevantes de alta. Trazabilidad de este requisito y sus escenarios: HU-003, RN-018/019/020, RF-CON-003/005 y ADR-006. Matriz: `docs/requirements/traceability-matrix.md`.

#### Scenario: Alta confirmada con auditoría
- **WHEN** la transacción de alta manual confirma
- **THEN** queda un evento de creación asociado a la demanda, con su clave, referencias de catálogo, horas, snapshot, importe y estado inicial.

#### Scenario: Fallo de persistencia o confirmación
- **WHEN** falla la escritura de la demanda, la de su evento o la confirmación de la transacción
- **THEN** no queda una demanda nueva ni un evento huérfano y se informa un error seguro, sin SQL ni trazas.

### Requirement: Protección del formulario de registro
**DR-08.** El alta MUST validarse en servidor, protegerse contra CSRF y escapar los datos mostrados. El formulario persistente MUST estar disponible bajo el perfil de persistencia. Trazabilidad de este requisito y sus escenarios: HU-003, RF-CON-005, ADR-005/007, `docs/requirements/traceability-matrix.md` y `openspec/specs/local-persistence/spec.md`.

#### Scenario: Envío sin protección CSRF válida
- **WHEN** se intenta registrar con un token CSRF ausente o inválido
- **THEN** el envío se rechaza antes de mutar datos.

#### Scenario: Error de entrada y arranque predeterminado
- **WHEN** se devuelve una entrada inválida en el formulario
- **THEN** se escapa su contenido y se muestra un mensaje seguro. En el arranque sin persistencia, las rutas de alta no están disponibles.
