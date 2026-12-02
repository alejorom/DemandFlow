# Plantilla de ficha Java

Inserta la ficha en el documento del paquete. Usa el nombre Java como encabezado estable y enlaza la fuente. Agrupa accesores mecánicos si compartir la firma y el efecto evita repetir información. Si un apartado carece de aplicación, indícalo cuando la omisión pueda causar dudas.

```markdown
## NombreDelTipo

[Fuente](ruta-relativa). Paquete y tipo Java. Explica en una o dos frases
qué hace y en qué recorrido aparece.

**Responsabilidad y dependencias**. Capa, invocadores, dependencias, perfil
y límite de transacción cuando apliquen.

**Atributos y anotaciones**. Nombre, tipo, significado, valor inicial,
nulabilidad, mapeo y efecto de cada anotación pertinente.

**Constructores y métodos**.

| Firma | Parámetros y precondiciones | Retorno o efecto | Excepciones y condición |
| --- | --- | --- | --- |
| nombre(Tipo parámetro) | Significado, nulabilidad y límites | Valor o efecto de void | Tipo y situación |

**Ejemplo**. Entrada ficticia, método recorrido y resultado observable.
Incluye un límite o rechazo cuando ayude a explicar el comportamiento.

**Trazabilidad**. HU, RN, RF y ADR aplicables, capacidad y escenario
OpenSpec, caso de prueba y evidencia histórica identificable.

### TipoAnidado
Describe su categoría, componentes, restricciones y uso si tiene contrato propio.
```

Puedes presentar un contrato breve en prosa cuando conserve los mismos datos. Para tipos de prueba, identifica el escenario y el método que lo verifica en [pruebas y trazabilidad](../pruebas-y-trazabilidad.md).
