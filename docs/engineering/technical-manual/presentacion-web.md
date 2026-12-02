# Presentación web

En MVC, el controlador interpreta la petición, el modelo contiene los datos y la vista convierte el modelo en HTML. Por ejemplo, `PeriodController.detail(Long)` carga un `PeriodView`, prepara un `StateForm` con la versión vigente y devuelve un `ModelAndView` para la plantilla de detalle. Thymeleaf muestra los datos del período y genera el formulario de cambio de estado.

## Rutas

Los sufijos se aplican a las dos bases, `/tariffs/periods` y `/tariffs/rates`. Las rutas se registran con `persistence`.

| Método y sufijo | Períodos | Tarifas |
| --- | --- | --- |
| `GET` en la base | Listado con estados | Listado con estados y disponibilidad |
| `GET /new` | Formulario de alta | Formulario de alta con períodos y tipos |
| `GET /{id}` | Detalle y acciones de estado | Detalle y acciones de estado |
| `GET /{id}/edit` | Formulario de etiqueta y fechas | Formulario de corrección del importe |
| `POST` en la base | Alta con `PeriodForm` | Alta con `RateForm.Create` |
| `POST /{id}/edit` | Edición con `PeriodForm.Edit` | Corrección con `RateForm.Edit` |
| `POST /{id}/deactivate` | Baja lógica con `StateForm` | Baja lógica con `StateForm` |
| `POST /{id}/reactivate` | Reactivación con `StateForm` | Reactivación con `StateForm` |

## Qué cruza cada límite

En una edición de tarifa, `@PathVariable` toma el identificador de la URL y `@ModelAttribute("form")` prepara el DTO de entrada. `@InitBinder` limita los campos a `amountCOP` y `expectedVersion`, además de `_csrf`. `@Valid` y `BindingResult` permiten volver a mostrar el formulario con sus entradas y errores. El controlador rechaza campos no permitidos o repetidos. El servicio recibe valores Java convertidos y devuelve un `RateView` de salida.

Las [plantillas de tarifas](../../../src/main/resources/templates/tariffs/rates/) y [períodos](../../../src/main/resources/templates/tariffs/periods/) usan `th:object` y `th:field` para vincular formularios, `th:action` para las rutas y `th:text` para mostrar texto escapado. Los [fragmentos compartidos](../../../src/main/resources/templates/tariffs/fragments.html) reúnen elementos de navegación, estilos y errores. [La vista de error](../../../src/main/resources/templates/error.html) proporciona una respuesta genérica.

## Cómo termina un POST

| Resultado | Respuesta observable |
| --- | --- |
| Operación satisfactoria | Redirección al detalle, seguida de un `GET` del navegador. Es el patrón Post/Redirect/Get. |
| Entrada inválida | Formulario con errores y valores recibidos, normalmente HTTP 200. Se omite la llamada de escritura. |
| Solapamiento, duplicado, estado incompatible o versión obsoleta | HTTP 409 con mensaje y la versión enviada todavía en el formulario. El usuario puede recargar para obtener la versión vigente. |
| Registro ausente o conflicto de referencia clasificado | HTTP 404 con vista de error genérica. |
| Fallo de auditoría o excepción inesperada | HTTP 500 con vista de error genérica. En una escritura fallida, la transacción termina antes de clasificar el resultado. |
| CSRF ausente o inválido | HTTP 403 desde la cadena de filtros, antes del controlador. |

Consulta [las fichas web](referencia-java/tariffs-web.md), [los recorridos de catálogo](modulos/tariffs.md) y la [guía de uso](../../user-guide/manage-tariffs.md).
