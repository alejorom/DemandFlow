# Referencia Java

Las fichas están agrupadas por paquete bajo `io.github.alejorom.demandflow`. Cada encabezado corresponde a un tipo y enlaza a su archivo fuente. Los tipos anidados con contrato propio se describen junto a su tipo contenedor. Para interpretar una ficha, empieza por el [mapa de arquitectura](../arquitectura-y-estructura.md).

| Paquete | Tipos de nivel superior |
| --- | --- |
| [Raíz y config](configuracion.md) | [DemandFlowApplication](configuracion.md#demandflowapplication), [CatalogPersistenceConfiguration](configuracion.md#catalogpersistenceconfiguration), [PersistenceConfiguration](configuracion.md#persistenceconfiguration), [PersistenceFailureAnalyzer](configuracion.md#persistencefailureanalyzer), [SafeWebExceptionHandler](configuracion.md#safewebexceptionhandler), [WebSecurityConfiguration](configuracion.md#websecurityconfiguration). |
| [tariffs.web](tariffs-web.md) | [PeriodController](tariffs-web.md#periodcontroller), [RateController](tariffs-web.md#ratecontroller), [PeriodForm](tariffs-web.md#periodform), [RateForm](tariffs-web.md#rateform), [StateForm](tariffs-web.md#stateform), [CatalogWebSupport](tariffs-web.md#catalogwebsupport), [CatalogWebExceptionHandler](tariffs-web.md#catalogwebexceptionhandler). |
| [tariffs.application](tariffs-application.md) | [TariffPeriodService](tariffs-application.md#tariffperiodservice), [HourlyRateService](tariffs-application.md#hourlyrateservice), [CatalogFailureTranslator](tariffs-application.md#catalogfailuretranslator). |
| [tariffs.domain](tariffs-domain.md) | [TariffPeriod](tariffs-domain.md#tariffperiod), [HourlyRate](tariffs-domain.md#hourlyrate), [RequirementType](tariffs-domain.md#requirementtype), [CatalogConflictException](tariffs-domain.md#catalogconflictexception). |
| [tariffs.persistence](tariffs-persistence.md) | [TariffPeriodRepository](tariffs-persistence.md#tariffperiodrepository), [HourlyRateRepository](tariffs-persistence.md#hourlyraterepository), [RequirementTypeRepository](tariffs-persistence.md#requirementtyperepository). |
| [audit.application y audit.persistence](audit.md) | [CatalogAuditWriter](audit.md#catalogauditwriter), [CatalogAuditInsert](audit.md#catalogauditinsert), [CatalogAuditEvent](audit.md#catalogauditevent). |

La [plantilla de ficha](plantilla-clase.md) describe los campos de mantenimiento. Los [casos de prueba y escenarios](../pruebas-y-trazabilidad.md) suministran el recorrido completo de contraste.
