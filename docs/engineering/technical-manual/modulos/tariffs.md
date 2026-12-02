# Módulo tariffs

`tariffs` mantiene vigencias y tarifas de HU-001 y HU-002. Una vigencia puede durar un día o abarcar varios meses. Sus extremos cuentan como días incluidos y los intervalos se comparan también con registros inactivos. Los tipos `Soporte` y `Feature` se cargan en V2. Una tarifa conserva el mismo período y tipo tras el alta. Su disponibilidad combina su estado y el de la vigencia, sin almacenamiento adicional.

## Recorrido satisfactorio

Supón un período activo sin solapamientos, del 1 al 31 de marzo de 2030, y un formulario de edición que cambia solo su etiqueta a «Marzo 2030». `PeriodController.update` valida campos y versión, consulta el período para preparar la página de retorno y llama a `TariffPeriodService.edit`. En la transacción de escritura, el servicio bloquea la fila, comprueba la versión, valida el intervalo y consulta solapamientos excluyendo la fila editada. Hibernate sincroniza el cambio y el escritor añade el evento del campo `label` con antes y después. Después del commit, el controlador redirige al detalle y un nuevo `GET` muestra la etiqueta.

```mermaid
sequenceDiagram
    accTitle: Edición de período y auditoría
    participant B as Navegador
    participant F as Filtros de seguridad
    participant C as PeriodController
    participant S as TariffPeriodService (proxy)
    participant A as CatalogAuditWriter / CatalogAuditInsert
    participant D as PostgreSQL
    B->>F: POST /tariffs/periods/{id}/edit
    F->>C: Petición con CSRF válido
    C->>S: get(id) para preparar la página
    S->>D: SELECT del período
    S-->>C: PeriodView
    alt Hay errores de entrada
        C-->>B: Formulario con errores, sin comando
    else Entrada válida
        C->>S: edit con expectedVersion y campos
        S->>D: Bloquear la fila
        S->>S: Comparar expectedVersion
        opt Versión coincidente
            S->>D: Consultar solapamiento tras validar el intervalo
        end
        alt Versión obsoleta o solapamiento detectado
            S->>D: Terminar transacción sin cambios
            S-->>C: Excepción de conflicto
            C-->>B: HTTP 409 con mensaje seguro
        else Guardado válido
            alt Sin cambios efectivos
                S->>D: Confirmar sin escrituras
                S-->>C: PeriodView vigente
                C-->>B: Redirección al detalle
            else Cambio efectivo
                S->>D: Flush del período
                S->>A: Registrar diferencias
                A->>D: Intentar insertar los eventos de la mutación
                alt Escrituras y confirmación satisfactorias
                    S->>D: Commit en el proxy
                    S-->>C: PeriodView
                    C-->>B: Redirección al detalle
                    B->>F: GET /tariffs/periods/{id}
                    F->>C: Petición al detalle
                    C->>S: get(id)
                    S->>D: Leer valor confirmado
                    S-->>C: PeriodView
                    C-->>B: HTML del detalle
                else Fallo de inserción clasificado como AUDIT_FAILURE
                    S->>D: Rollback de los cambios de la transacción
                    S-->>C: Excepción de persistencia
                    C-->>B: HTTP 500 con vista genérica
                end
            end
        end
    end
```

El guardado efectivo se distingue de reenviar valores equivalentes. En el segundo caso, el servicio devuelve los datos vigentes sin modificar la entidad ni añadir eventos. Un solapamiento que surge entre las comprobaciones de dos peticiones puede llegar a la exclusión GiST de PostgreSQL. El caso que pierde recibe un conflicto y la transacción se revierte.

## Segundo recorrido, tarifa y período inactivo

Desde `GET /tariffs/rates/new`, `RateController` prepara tipos y períodos. Un `POST /tariffs/rates` válido para una tarifa ficticia de `100000.50` COP/h de `Soporte` llega a `HourlyRateService.create`. El servicio valida el ID del período, bloquea la fila y comprueba el estado. Después verifica el tipo, valida el importe y comprueba que el par sea único. La inserción de tarifa y el registro de sus campos iniciales comparten transacción. El detalle posterior obtiene los estados de tarifa y período en una sola proyección.

Si se desactiva el período, la tarifa puede mantener su estado activo y aparecer como no disponible. La corrección de su importe sigue admitida. Una reactivación de tarifa bajo un período inactivo devuelve 409. En la corrección de una tarifa existente, el servicio obtiene primero el identificador escalar del período, bloquea ese período y recién entonces carga la tarifa. Esa secuencia ordena las escrituras concurrentes. La versión esperada detecta formularios obsoletos y `@Version` protege la actualización persistente.

Para seguir el código, consulta [servicios](../referencia-java/tariffs-application.md), [dominio](../referencia-java/tariffs-domain.md), [repositorios](../referencia-java/tariffs-persistence.md), [rutas](../presentacion-web.md) y [auditoría](audit.md).
