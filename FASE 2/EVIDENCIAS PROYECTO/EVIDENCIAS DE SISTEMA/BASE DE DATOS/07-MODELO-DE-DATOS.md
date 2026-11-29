# Modelo de datos — Smart RDP

> Proyecto de Título PTY4614-002D · Equipo 3 · Duoc UC, Sede San Bernardo
> Versión: modelo vigente: libro de operaciones y movimientos, con productos clave del panel de analítica (V4) y proveedores en los lotes (V5) y versión de sesión de los usuarios (V6) · 29-11-2026

## 1. Propósito y fuente

Este documento describe el modelo de datos relacional de Smart RDP: el diagrama entidad-relación, el diccionario de datos de cada tabla y las reglas de integridad.

**Fuente.** El esquema se define en `backend/src/main/resources/db/migration/` (migraciones de Flyway: `V1__esquema.sql`, `V2__blindaje_libro_y_catalogos.sql`, `V3__eventos.sql`, `V4__productos_clave.sql`, `V5__proveedores.sql` y `V6__version_sesion.sql`) y se contrastó con la base de desarrollo (PostgreSQL 18, base `smartrdp`) y con las entidades JPA del backend (`backend/src/main/java/com/smartrdp/backend`). Hibernate solo **valida** que las entidades coincidan con ese esquema (`spring.jpa.hibernate.ddl-auto=validate`); no crea ni modifica tablas. Las reglas de integridad que cruzan tablas las garantizan triggers de PostgreSQL definidos en la misma migración. Las tablas `eventos` (V3, una agenda) y `productos_clave` (V4, una preferencia de cada usuario para el panel de analítica) no son registros contables: no llevan triggers ni auditoría. La tabla `proveedores` (V5) es un mantenedor, como `categorias` (se deshabilita, no se borra); no lleva triggers propios ni auditoría. Su única relación es la columna opcional `lotes.proveedor_id`, que agrega la misma migración; como es DDL, el trigger que protege la inmutabilidad de los lotes (que vigila `UPDATE` y `DELETE`) no interviene.

**Cómo leer el diagrama.** La notación es de pata de gallo (crow's foot): `||` exactamente uno, `|o` cero o uno, `o{` cero o muchos, `|{` uno o muchos. Para no recargar el diagrama se omiten las columnas comunes `created_at` y `updated_at` (ver sección 3). El stock no es una columna de ninguna tabla: se calcula con vistas a partir del libro de operaciones y movimientos (ver 3.17).

## 2. Diagrama entidad-relación

```mermaid
---
config:
  layout: elk
---
erDiagram
    ROLES ||--o{ USUARIOS : tiene
    USUARIOS ||--o{ SOLICITUDES : solicita
    USUARIOS |o--o{ SOLICITUDES : resuelve
    USUARIOS ||--o{ OPERACIONES : registra
    USUARIOS ||--o{ EVENTOS : crea
    PRODUCTOS_CLAVE }o--|| USUARIOS : "pertenece a"

    ESTADOS_SOLICITUD ||--o{ SOLICITUDES : "estado de"
    SOLICITUDES |o--o{ SOLICITUDES : "es devolucion de"
    SOLICITUDES ||--|{ DETALLE_SOLICITUDES : contiene
    PRODUCTOS ||--o{ DETALLE_SOLICITUDES : "se pide en"

    SOLICITUDES |o--o| OPERACIONES : "se cumple con"
    TIPOS_OPERACION ||--o{ OPERACIONES : clasifica
    OPERACIONES |o--o| OPERACIONES : "es corregida por"
    OPERACIONES ||--|{ MOVIMIENTOS : contiene

    LOTES ||--o{ MOVIMIENTOS : afecta
    PRODUCTOS ||--o{ LOTES : tiene
    PRODUCTOS_CLAVE }o--|| PRODUCTOS : "apunta a"
    PROVEEDORES |o--o{ LOTES : "provee"
    CATEGORIAS ||--o{ PRODUCTOS : clasifica
    UNIDADES_MEDIDA ||--o{ PRODUCTOS : mide

    ROLES {
        bigint id PK
        varchar codigo UK
        varchar nombre
        boolean activo
    }
    USUARIOS {
        bigint id PK
        bigint rol_id FK
        varchar nombre
        varchar email UK
        varchar password
        boolean activo
    }
    ESTADOS_SOLICITUD {
        bigint id PK
        varchar codigo UK "PENDIENTE, APROBADA, RECHAZADA"
        varchar nombre
    }
    SOLICITUDES {
        bigint id PK
        bigint estado_id FK
        bigint solicitante_id FK
        bigint bodeguero_id FK "quien resuelve"
        bigint solicitud_origen_id FK "nulo = pedido, con valor = devolucion"
        varchar observacion
    }
    DETALLE_SOLICITUDES {
        bigint id PK
        bigint solicitud_id FK
        bigint producto_id FK
        int cantidad_solicitada
    }
    TIPOS_OPERACION {
        bigint id PK
        varchar codigo UK "COMPRA, MERMA, ENTREGA_PEDIDO..."
        varchar nombre
        smallint sentido "1 entra, -1 sale"
        varchar solicitud_requerida "nulo, PEDIDO o DEVOLUCION"
        boolean seleccionable
    }
    OPERACIONES {
        bigint id PK
        bigint tipo_id FK
        bigint usuario_id FK
        bigint solicitud_id FK "unico, opcional"
        bigint operacion_corregida_id FK "opcional"
        varchar nota
    }
    MOVIMIENTOS {
        bigint id PK
        bigint operacion_id FK
        bigint lote_id FK
        int cantidad "siempre positiva"
    }
    LOTES {
        bigint id PK
        bigint producto_id FK
        varchar numero_lote
        date fecha_vencimiento
        int costo_unitario "opcional"
        bigint proveedor_id FK "opcional"
    }
    PRODUCTOS {
        bigint id PK
        bigint categoria_id FK
        bigint unidad_medida_id FK
        varchar nombre
        varchar codigo_ptv UK
        varchar codigo UK
        boolean es_perecible
        int costo_unitario "referencia, opcional"
        int stock_minimo
        int stock_critico
        boolean activo
    }
    EVENTOS {
        bigint id PK
        bigint creado_por FK
        varchar titulo
        date fecha
        time hora "nulo = todo el dia"
        varchar descripcion "opcional"
    }
    PRODUCTOS_CLAVE {
        bigint id PK
        bigint usuario_id FK "unico con producto_id"
        bigint producto_id FK "unico con usuario_id"
    }
    PROVEEDORES {
        bigint id PK
        varchar rut UK "normalizado, 12345678-5"
        varchar nombre "unico sin distinguir mayusculas"
        boolean activo
    }
    CATEGORIAS {
        bigint id PK
        varchar nombre UK
        boolean requiere_ptv
        boolean activo
    }
    UNIDADES_MEDIDA {
        bigint id PK
        varchar nombre UK
        boolean activo
    }
```

### 2.1 Tablas de auditoría

Hibernate Envers guarda el historial de **solicitudes** y **usuarios**. El libro de operaciones y movimientos no necesita Envers: es inmutable por diseño (triggers), así que ya es su propio historial.

```mermaid
erDiagram
    REVINFO ||--o{ SOLICITUDES_AUD : "revisión"
    REVINFO ||--o{ USUARIOS_AUD : "revisión"
    REVINFO {
        int rev PK
        bigint revtstmp
        varchar usuario_email
    }
    SOLICITUDES_AUD {
        bigint id PK
        int rev PK
        smallint revtype
        bigint estado_id
        bigint solicitante_id
        bigint bodeguero_id
        bigint solicitud_origen_id
        varchar observacion
    }
    USUARIOS_AUD {
        bigint id PK
        int rev PK
        smallint revtype
        boolean activo
        varchar email
        varchar nombre
        bigint rol_id
    }
```

## 3. Diccionario de datos

### 3.1 Columnas comunes

Todas las tablas de negocio (no las de auditoría) heredan de `BaseEntity` estas tres columnas:

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `id` | bigint | No | Clave primaria generada por la base. |
| `created_at` | timestamp | No | Fecha y hora de creación de la fila. |
| `updated_at` | timestamp | No | Fecha y hora de la última modificación. |

### 3.2 `roles`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `codigo` | character varying(20) | No | Código estable que usa el backend (`ADMIN`, `BODEGUERO`, `EMPLEADO`). |
| `nombre` | character varying(50) | No | Nombre para mostrar. |
| `activo` | boolean | No | `false` si el rol deja de usarse. |

### 3.3 `estados_solicitud`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `codigo` | character varying(20) | No | Código estable (`PENDIENTE`, `APROBADA`, `RECHAZADA`). |
| `nombre` | character varying(50) | No | Nombre para mostrar. |

### 3.4 `tipos_operacion`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `codigo` | character varying(30) | No | Código estable del tipo (p. ej. `COMPRA`, `MERMA`, `ENTREGA_PEDIDO`). |
| `nombre` | character varying(60) | No | Nombre para mostrar. |
| `sentido` | smallint | No | `1` si la operación suma stock, `-1` si lo resta. El signo de cada movimiento sale de aquí. |
| `solicitud_requerida` | character varying(10) | Sí | `PEDIDO` o `DEVOLUCION` si la operación solo puede nacer de una solicitud de ese tipo; nulo si es manual. |
| `seleccionable` | boolean | No | `true` si el bodeguero puede elegirlo al registrar a mano; los que nacen de una solicitud o de una corrección son `false`. |

### 3.5 `categorias`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `nombre` | character varying(50) | No | Nombre único de la categoría. |
| `activo` | boolean | No | `false` si la categoría se desactivó (no se borra). |
| `requiere_ptv` | boolean | No | `true` si los productos de la categoría se identifican con código PTV (vinos y licores). |

### 3.6 `unidades_medida`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `nombre` | character varying(50) | No | Nombre único de la unidad (kg, litro, unidad…). |
| `activo` | boolean | No | `false` si la unidad se desactivó. |

### 3.7 `usuarios`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `rol_id` | bigint | No | Rol del usuario (`roles`). Clave foránea a `roles.id`. |
| `nombre` | character varying(100) | No | Nombre completo. |
| `email` | character varying(150) | No | Correo único (la base lo exige único y el backend lo compara sin distinguir mayúsculas). |
| `password` | character varying(255) | No | Hash BCrypt de la contraseña. |
| `activo` | boolean | No | `false` si el usuario se desactivó (no se borra). |
| `version_sesion` | integer | No | Versión de sesión (migración `V6`, valor inicial 0). El token la lleva; cambiar la contraseña o desactivar al usuario la incrementa y los tokens anteriores dejan de valer. No se audita con Envers. |

### 3.8 `productos`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `categoria_id` | bigint | No | Categoría del producto. Clave foránea a `categorias.id`. |
| `unidad_medida_id` | bigint | No | Unidad en la que se cuenta el producto. Clave foránea a `unidades_medida.id`. |
| `nombre` | character varying(150) | No | Nombre del producto. |
| `codigo_ptv` | character varying(20) | Sí | Código PTV (vinos y licores); único. |
| `codigo` | character varying(20) | Sí | Código interno del resto de los productos; único. |
| `es_perecible` | boolean | No | `true` si sus lotes deben informar fecha de vencimiento. |
| `stock_minimo` | integer | No | Umbral bajo el cual el estado de stock pasa a `BAJO`. |
| `stock_critico` | integer | No | Umbral bajo el cual pasa a `CRITICO`; no puede superar al mínimo. |
| `costo_unitario` | integer | Sí | Costo de referencia en pesos: se sugiere al ingresar un lote (y lo toma el lote si no se indica otro, salvo en las compras, que exigen el suyo). La valorización usa el costo del lote. |
| `activo` | boolean | No | `false` si el producto se desactivó (no se borra). |

### 3.9 `lotes`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `producto_id` | bigint | No | Producto al que pertenece la tanda. Clave foránea a `productos.id`. |
| `numero_lote` | character varying(50) | Sí | Número de lote del proveedor, si lo hay. |
| `fecha_vencimiento` | date | Sí | Fecha de vencimiento; nula en productos no perecibles. El FEFO descuenta primero el que vence antes. |
| `costo_unitario` | integer | Sí | Costo en pesos de esta tanda. La base lo admite nulo, pero el backend lo exige en las compras (`COMPRA`): el panel de analítica lo usa para valorizar el consumo, las pérdidas y el historial de precios de compra. En las demás entradas, si no se indica, el lote toma el costo de referencia del producto. Un lote no se modifica después de creado. |
| `proveedor_id` | bigint | Sí | Proveedor al que se le compró la tanda (`proveedores`). Clave foránea a `proveedores.id`, con el índice `ix_lotes_proveedor`. La base lo admite nulo; el backend lo exige en las compras y es opcional en el inventario inicial y en los ajustes. Los lotes creados antes de la migración `V5` quedan sin proveedor y, por ser inmutables, no se les asigna uno después. |

### 3.10 `solicitudes`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `estado_id` | bigint | No | Estado de la solicitud (`estados_solicitud`). Clave foránea a `estados_solicitud.id`. |
| `solicitante_id` | bigint | No | Empleado que la hizo. Clave foránea a `usuarios.id`. |
| `bodeguero_id` | bigint | Sí | Quien la resolvió; nulo mientras está pendiente. Clave foránea a `usuarios.id`. |
| `solicitud_origen_id` | bigint | Sí | Nulo = es un pedido; con valor = es una devolución de ese pedido. Clave foránea a `solicitudes.id`. |
| `observacion` | character varying(300) | Sí | Texto libre opcional. |

### 3.11 `detalle_solicitudes`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `solicitud_id` | bigint | No | Solicitud a la que pertenece la línea. Clave foránea a `solicitudes.id`. |
| `producto_id` | bigint | No | Producto pedido o devuelto; único dentro de la solicitud. Clave foránea a `productos.id`. |
| `cantidad_solicitada` | integer | No | Cantidad pedida (o a devolver); mayor que cero. Lo entregado no se guarda aquí: se calcula del libro. |

### 3.12 `operaciones`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `tipo_id` | bigint | No | Tipo de operación (`tipos_operacion`). Clave foránea a `tipos_operacion.id`. |
| `usuario_id` | bigint | No | Quien movió el stock. Clave foránea a `usuarios.id`. |
| `solicitud_id` | bigint | Sí | Solicitud que cumple la operación; única, así una solicitud no se aprueba dos veces. Clave foránea a `solicitudes.id`. |
| `operacion_corregida_id` | bigint | Sí | Solo en correcciones: la operación que contrarresta; única, así una operación se corrige a lo más una vez. Clave foránea a `operaciones.id`. |
| `nota` | character varying(300) | Sí | Texto libre del registro. |

### 3.13 `movimientos`

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `operacion_id` | bigint | No | Operación a la que pertenece la línea. Clave foránea a `operaciones.id`. |
| `lote_id` | bigint | No | Lote afectado. Clave foránea a `lotes.id`. |
| `cantidad` | integer | No | Cantidad siempre positiva; suma o resta según el sentido del tipo de la operación. |

### 3.14 `eventos`

Agenda compartida del calendario de los bodegueros (migración `V3`). Es una agenda, no un registro histórico: no tiene Envers ni triggers, y cualquier bodeguero puede ver, crear, editar y borrar cualquier evento (el acceso se restringe por rol en la API, no por fila). Tiene un índice por `fecha` (`ix_eventos_fecha`) para filtrar por día.

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `titulo` | character varying(120) | No | Título del evento; no puede quedar vacío ni solo con espacios (`ck_eventos_titulo`). |
| `fecha` | date | No | Día del evento. |
| `hora` | time | Sí | Hora del evento; nula significa que dura todo el día. |
| `descripcion` | character varying(500) | Sí | Detalle opcional. |
| `creado_por` | bigint | No | Bodeguero que agendó el evento. Clave foránea a `usuarios.id`; solo lo identifica, no limita quién puede editarlo. |

### 3.15 `productos_clave`

Lista personal de productos que cada usuario sigue de cerca en el panel de analítica (migración `V4`). Cada fila dice «este usuario marcó este producto como clave»; la lista de un usuario es independiente de la de los demás. Es una preferencia, no un registro contable: no tiene Envers ni triggers, y se reemplaza completa cada vez que el usuario guarda su selección (el backend borra las filas de ese usuario y inserta las nuevas, con un máximo de 50 productos). El panel la usa en el bloque «productos clave por usuario» y para elegir qué productos seguir; al listarla, el backend omite los productos desactivados, aunque su fila siga existiendo.

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `usuario_id` | bigint | No | Usuario dueño de la lista. Clave foránea a `usuarios.id` con `ON DELETE CASCADE`. |
| `producto_id` | bigint | No | Producto marcado como clave. Clave foránea a `productos.id` con `ON DELETE CASCADE`. |

Además de las columnas comunes (`id`, `created_at`, `updated_at`, ver 3.1):

- **Unicidad.** (`usuario_id`, `producto_id`) es único (`uq_productos_clave_usuario_producto`): un producto aparece una sola vez en la lista de un usuario.
- **Índice.** `ix_productos_clave_usuario` sobre `usuario_id`, para traer la lista de un usuario.
- **Borrado en cascada.** Si se borrara el usuario o el producto, desaparecería la fila. En la práctica no ocurre, porque ni los usuarios ni los productos se borran (se desactivan, ver sección 4); la cascada solo evita filas huérfanas.
- **Cardinalidad.** Un usuario tiene cero o muchas filas y un producto puede ser clave de cero o muchos usuarios: la tabla resuelve la relación muchos a muchos entre `usuarios` y `productos`.

### 3.16 `proveedores`

A quién se le compra (migración `V5`). Es un mantenedor de la bodega, como `categorias`: no es un registro contable, no tiene Envers ni triggers, y un proveedor no se borra, se deshabilita. Cada lote puede apuntar a su proveedor mediante `lotes.proveedor_id` (ver 3.9); la pantalla de lotes y el panel de analítica lo usan para filtrar y para comparar precios y compras por proveedor.

| Columna | Tipo | ¿Nulo? | Descripción |
|---|---|---|---|
| `rut` | character varying(12) | No | RUT del proveedor, guardado normalizado (`12345678-5`: sin puntos, con guion, `K` en mayúscula y sin ceros a la izquierda). Único (`uq_proveedores_rut`). |
| `nombre` | character varying(100) | No | Nombre o razón social. Único sin distinguir mayúsculas ni minúsculas (índice `uq_proveedores_nombre` sobre `lower(nombre)`). |
| `activo` | boolean | No | `false` si el proveedor se deshabilitó (no se borra); un proveedor deshabilitado no se puede elegir en entradas nuevas, pero sus lotes lo conservan. |

Además de las columnas comunes (`id`, `created_at`, `updated_at`, ver 3.1):

- **RUT validado.** El backend acepta el RUT con o sin puntos y guion, valida el dígito verificador con el módulo 11 y lo guarda normalizado; el cuerpo debe tener 7 u 8 dígitos sin contar ceros a la izquierda, así que `00000000-0` no es un RUT. La base solo exige que sea único.
- **Herencia en el backend.** `Proveedor` extiende `BaseEntity` y no `CatalogoEntity` (desvío justificado): `CatalogoEntity.nombre` tiene largo 50 y un criterio de unicidad distinto, mientras que el proveedor necesita nombre de 100 caracteres, unicidad por `lower(nombre)` y además un RUT único.
- **Cardinalidad.** Un proveedor tiene cero o muchos lotes y un lote tiene cero o un proveedor.
- **Sin CHECK de obligatoriedad.** Que una compra exija proveedor no cabe en una fila de `lotes` (depende del tipo de la operación que crea el lote), así que la regla vive en el servicio (ver sección 4).

### 3.17 Vistas de inventario

El stock **no se guarda**: se calcula con estas vistas, que son la única fuente de verdad.

- **`saldo_lote`** — Saldo de cada lote: entradas menos salidas del libro. Columnas: `lote_id`, `producto_id`, `fecha_vencimiento`, `costo_unitario`, `saldo`.
- **`stock_producto`** — Stock de cada producto (suma de saldos), su valor (saldo por costo de cada lote; nulo si ningún lote tiene costo) y su estado (`NORMAL`, `BAJO`, `CRITICO`, `AGOTADO`). El vencimiento más próximo no está aquí: se obtiene de `saldo_lote`. Columnas: `producto_id`, `stock`, `valor`, `estado`.
- **`solicitado_vs_entregado`** — Por solicitud y producto: lo solicitado, lo entregado y si es un agregado (entregado sin haber sido pedido). Columnas: `solicitud_id`, `producto_id`, `cantidad_solicitada`, `cantidad_entregada`, `agregado`.
- **`devolvible_lote`** — Por pedido y lote: cuánto se entregó, cuánto se devolvió y cuánto aún se puede devolver. Columnas: `pedido_id`, `lote_id`, `producto_id`, `movimiento_id`, `entregado`, `devuelto`, `devolvible`.

### 3.18 Tablas de auditoría (Envers)

`revinfo` guarda una fila por revisión (marca de tiempo y correo de quien la hizo); `solicitudes_aud` y `usuarios_aud` copian las columnas auditadas de la tabla de negocio más `rev` y `revtype` (0 alta, 1 modificación, 2 baja).

| Tabla | Columnas | Descripción |
|---|---|---|
| `revinfo` | `rev` (PK), `revtstmp`, `usuario_email` | Una fila por revisión: número, fecha y hora (en milisegundos) y correo del autor. |
| `solicitudes_aud` | `id`, `rev`, `revtype`, `estado_id`, `solicitante_id`, `bodeguero_id`, `solicitud_origen_id`, `observacion` | Historial de cada solicitud. |
| `usuarios_aud` | `id`, `rev`, `revtype`, `activo`, `email`, `nombre`, `rol_id` | Historial de cada usuario. **No tiene columna de contraseña.** |

En las tablas `_aud`, `rev` es clave foránea de `revinfo.rev` y la clave primaria es (`id`, `rev`).

## 4. Reglas de integridad

Criterio: lo que cabe en una fila lo garantiza la base con `CHECK`, `UNIQUE` o clave foránea; lo que cruza tablas o suma filas lo garantiza un trigger de PostgreSQL. El backend valida antes para dar mensajes claros, pero **no es la única defensa**.

| Regla | Dónde se aplica |
|---|---|
| Un producto tiene exactamente uno de los dos códigos: `codigo_ptv` si su categoría tiene `requiere_ptv`, `codigo` en las demás. | Backend (`ProductoService`); únicos en la base. |
| El correo de un usuario es único sin distinguir mayúsculas; el nombre de un empleado activo también (la vista pública los lista por nombre). | Base (único) y backend (`UsuarioAdminService`). |
| El libro es inmutable: no se modifica ni se borra una operación, un movimiento ni un lote; se corrige con una operación contraria (espejo exacto), a lo más una vez por operación. | Trigger `INM` y `uq_operaciones_corregida`. |
| Ningún lote queda con saldo negativo, aunque dos personas operen a la vez. | Trigger T1 (diferido) más bloqueo de lotes en el backend. |
| Lo devuelto de un producto en un pedido no supera lo entregado en él. | Trigger T2 (diferido). |
| Una operación respeta su tipo: las que nacen de una solicitud la exigen, de la clase correcta y aún pendiente; las manuales no llevan solicitud. | Trigger T3. |
| Una devolución solo repone en lotes que ese pedido consumió, y el pedido de origen debe estar aprobado. | Triggers T2 y T4. |
| Una solicitud está `APROBADA` si y solo si tiene su operación; no se aprueba dos veces. | Triggers T5a/T5b (diferidos) y `uq_operaciones_solicitud`. |
| Toda operación tiene al menos un movimiento, y todo lote nace con una entrada. | Triggers T6 y T7 (diferidos). |
| Una solicitud resuelta y su detalle no se modifican. | Trigger `INM`. |
| El significado de los tipos de operación no cambia (`codigo`, `sentido`, `solicitud_requerida`): reescribiría el stock pasado. | Trigger de `tipos_operacion` (V2). |
| El libro y los catálogos no se vacían con `TRUNCATE`; solo el repoblado de desarrollo lo habilita (`SET smartrdp.permitir_truncate = 'on'`). | Triggers `BEFORE TRUNCATE` (V2). |
| Las salidas descuentan por FEFO: primero el lote que vence antes. | Backend (`MovimientoService`). |
| En un pedido el bodeguero entrega, de cada producto solicitado, hasta lo que se pidió (o menos), y puede sumar otros productos que no se pidieron: esos son los «agregados». | Backend y vista `solicitado_vs_entregado`. |
| El panel de analítica calcula el consumo con el libro: entregas de pedidos (`ENTREGA_PEDIDO`) menos devoluciones (`DEVOLUCION`), valorizadas con el costo del lote; las mermas y los vencimientos se cuentan aparte como pérdidas. No cuentan las correcciones ni las operaciones que una corrección anuló. Los productos con neto 0 o negativo no aparecen en «productos más usados». Las líneas cuyo lote no tiene costo valen 0 y se informan como «sin costo». El filtro por proveedor se aplica sobre `lotes.proveedor_id`, y el bloque «Compras por proveedor» suma las compras del período a costo de lote (los lotes sin proveedor aparecen como «Sin proveedor»). | Backend (`PanelRepository` y `PanelService`). |
| Una compra exige el costo unitario de cada línea; sin él no se puede seguir el precio de compra de un producto. | Backend (`MovimientoService`); en la base `lotes.costo_unitario` admite nulo. |
| Los productos clave de un usuario no se repiten y no pasan de 50; al guardar, la lista se reemplaza completa. | Base (`uq_productos_clave_usuario_producto`) y backend (`ProductoClaveService`). |
| El RUT de un proveedor se valida (módulo 11) y se guarda normalizado; es único, y el nombre también lo es sin distinguir mayúsculas. | Backend (`Rut` y `ProveedorService`) y base (`uq_proveedores_rut` y `uq_proveedores_nombre`). |
| Una compra exige el proveedor de cada línea; en el inventario inicial y en los ajustes es opcional, pero si viene debe existir y estar habilitado. | Backend (`MovimientoService`); en la base `lotes.proveedor_id` admite nulo (no hay `CHECK`: la regla depende del tipo de la operación). |
| Los lotes anteriores a la migración `V5` quedan sin proveedor y no se les asigna después; el proveedor de un lote ya creado no se edita. | Inmutabilidad de `lotes` (trigger `INM` y `@Immutable`). |
| No se borran productos, categorías, unidades, proveedores ni usuarios: se desactivan con `activo = false`. | Backend. Las filas de `productos_clave` caerían en cascada si alguno de sus productos o usuarios se borrara. |

## 5. Valores permitidos

Los valores viven en tablas de catálogo (cargadas por la migración `V1`), no en `CHECK` de texto. `productos_clave` (V4) y `proveedores` (V5) no son catálogos de valores ni llevan valores permitidos: sus filas las crean los usuarios.

| Catálogo | Código | Significado |
|---|---|---|
| `roles` | `ADMIN` | Administrador: Analítica y Usuarios. |
| | `BODEGUERO` | Bodeguero: inventario, movimientos, solicitudes, mantenedores y Analítica. |
| | `EMPLEADO` | Empleado: usa la vista pública; no inicia sesión. |
| `estados_solicitud` | `PENDIENTE` | Esperando al bodeguero. |
| | `APROBADA` | Aprobada; ya tiene su operación. |
| | `RECHAZADA` | Rechazada; no afecta el stock. |
| `tipos_operacion` (suman) | `INVENTARIO_INICIAL`, `COMPRA`, `AJUSTE_ENTRADA` | Entradas manuales. |
| | `DEVOLUCION` | Reintegro al aprobar una devolución (nace de la solicitud). |
| | `CORRECCION_AUMENTA` | Corrige una salida manual. |
| `tipos_operacion` (restan) | `MERMA`, `VENCIMIENTO`, `CONSUMO_INTERNO`, `AJUSTE_SALIDA` | Salidas manuales. |
| | `ENTREGA_PEDIDO` | Salida al aprobar un pedido (nace de la solicitud). |
| | `CORRECCION_DISMINUYE` | Corrige una entrada manual. |

Una solicitud es un **pedido** si `solicitud_origen_id` es nulo y una **devolución** si apunta al pedido de origen. El estado de stock (`NORMAL`, `BAJO`, `CRITICO`, `AGOTADO`) no se guarda: lo calcula la vista `stock_producto` con los umbrales del producto.

## 6. Referencias

- Documentación de Mermaid: [Entity Relationship Diagrams](https://mermaid.js.org/syntax/entityRelationshipDiagram.html).
- GitHub Docs: [Creating diagrams](https://docs.github.com/en/get-started/writing-on-github/working-with-advanced-formatting/creating-diagrams).
