# Seguridad y límites operativos

El despliegue previsto es un equipo local protegido. `application.properties` limita HTTP a `127.0.0.1` y `compose.yaml` publica PostgreSQL en loopback. Spring Security permite las solicitudes sin identidad de usuario y conserva CSRF. La ausencia de autenticación limita el entorno de uso al modelo local del [ADR-007](../../architecture-decisions/ADR-007-security-baseline.md).

| Control | Dónde observarlo |
| --- | --- |
| Solicitudes de escritura protegidas | `WebSecurityConfiguration` conserva CSRF. Thymeleaf integra el token en formularios protegidos. `WebSecurityPersistenceIT` comprueba la configuración persistente. |
| Campos y salida HTML | Los controladores y `CatalogWebSupport` limitan los campos enlazables. Los formularios y el dominio validan en servidor. Thymeleaf usa `th:text` para etiquetas y mensajes con escape. |
| Cabeceras y recursos | CSP permite estilos propios e imágenes propias o `data:`, bloquea scripts, objetos y enmarcado y limita acciones de formulario al mismo origen. La cadena configura `X-Content-Type-Options` y deniega marcos. Bootstrap CSS se sirve desde los recursos locales. |
| Errores | `CatalogFailureTranslator` convierte causas en códigos y mensajes seguros después de finalizar la transacción. `SafeWebExceptionHandler` aplica la respuesta genérica cuando corresponde. El analizador de arranque clasifica fallos por categoría. |
| Secreto y privilegio | Los archivos externos proveen credenciales a Compose y Java según su uso. Los roles de migración y aplicación separan responsabilidades. V3 restringe las escrituras por tabla y columna. |
| Dato de auditoría | El servidor asigna origen, instante y valores de negocio permitidos. `LOCAL_USER` representa el origen local y carece de identidad personal asociada. |

Los parámetros, filtros y rutas se describen en [presentación web](presentacion-web.md) y [configuración](arranque-y-configuracion.md). El [estándar de seguridad](../security-standards.md) y la [guía operativa](../local-persistence-guide.md) reúnen las decisiones y procedimientos de protección del entorno.
