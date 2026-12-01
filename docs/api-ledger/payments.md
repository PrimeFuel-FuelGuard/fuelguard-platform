# Pagos de órdenes: registro, confirmación y reembolso

`PaymentsController` (módulo `payment`) expone ocho rutas bajo `/api/payments`. Este documento cubre siete. La consulta del distribuidor, `GET /api/payments/provider/{providerId}`, tiene su propio documento: [provider-payments.md](provider-payments.md).

| Endpoint | Para qué sirve | Quién lo usa |
|---|---|---|
| `POST /api/payments` | Registrar el pago de una orden | Empresa compradora de la orden |
| `POST /api/payments/{paymentId}/complete` | Confirmar el pago con su referencia de transacción | Empresa compradora o distribuidor de la orden |
| `POST /api/payments/{paymentId}/refund` | Reembolsar un pago completado | Empresa compradora o distribuidor de la orden |
| `GET /api/payments/{paymentId}` | Consultar un pago por id | Empresa compradora o distribuidor de la orden |
| `GET /api/payments/order/{orderId}` | Consultar el pago de una orden | Empresa compradora o distribuidor de la orden |
| `GET /api/payments/company/{companyId}` | Listar los pagos de una empresa compradora | Empresa compradora propietaria |
| `GET /api/payments` | Listar todos los pagos | Autoridad `ROLE_ADMIN` |

Las ocho rutas ya figuran en `T01-A-rest-ledger.md`. Este documento no cambia ningún endpoint, resource, migración ni snapshot.

## Cómo es un pago

Todas las rutas que devuelven un pago usan el mismo cuerpo (`PaymentResource`). Los valores del ejemplo son ilustrativos:

```json
{"id":9,"orderId":30,"companyId":4,"amount":50.0,"status":"PENDING","paymentMethod":"CASH","transactionReference":null,"paidAt":null}
```

| Campo | Qué es |
|---|---|
| `id` | Identificador del pago |
| `orderId`, `companyId` | Orden pagada y empresa compradora |
| `amount` | Importe, un número decimal |
| `status` | `PENDING`, `COMPLETED`, `FAILED` o `REFUNDED` |
| `paymentMethod` | `BANK_TRANSFER`, `CREDIT_CARD`, `DEBIT_CARD` o `CASH` |
| `transactionReference` | Referencia que informa quien confirma el pago. Vacía hasta confirmarlo |
| `paidAt` | Momento de la confirmación, sin zona horaria. Vacío hasta confirmarlo |

El pago no guarda moneda.

### Estados y transiciones

| Operación | Estado resultante | Notas |
|---|---|---|
| Registrar | `PENDING` | No toca la orden ni publica ningún evento |
| Confirmar | `COMPLETED` | Fija la referencia y `paidAt`. Publica `payment.completed.v1`; la orden pasa a `PAID` |
| Reembolsar | `REFUNDED` | Solo desde `COMPLETED`. Repetirlo conserva `REFUNDED` |

`FAILED` existe en el enum y en el método `Payment.fail()`, pero ninguna ruta ni servicio lo invoca: por la API no se llega a ese estado.

## Cómo se decide quién entra

La identidad sale del usuario autenticado, nunca del cuerpo de la petición. Se distinguen dos perfiles:

- **Empresa compradora:** usuario con `ROLE_BUYER` y `companyId`. Es dueño de la empresa cuyo id coincide con el suyo.
- **Distribuidor:** usuario con `ROLE_PROVIDER` y `providerId`. El distribuidor de una orden es el que figura en la propia orden.

Sin autenticar, cualquiera de las rutas responde 401 por la regla general de seguridad de la aplicación.

Los cuerpos de error dependen de dónde nace cada respuesta:

- Los 400, 404 de la creación, 409 y 500 usan el recurso compartido `{code, message, details}`.
- El 403 de `POST /api/payments` y los 404 de las demás rutas no llevan cuerpo.
- Los 403 de `GET /api/payments` y `GET /api/payments/company/{companyId}` nacen de `@PreAuthorize`. Según `GlobalExceptionHandler` llevan el cuerpo con código `FORBIDDEN`. Las pruebas solo comprueban el código de estado.

## Registrar un pago

`POST /api/payments` registra el pago de una orden de la empresa compradora autenticada.

```json
{"orderId":30,"companyId":4,"amount":50.0,"paymentMethod":"CASH"}
```

| Campo | Regla |
|---|---|
| `orderId` | Obligatorio. La orden debe existir |
| `companyId` | Obligatorio. Debe ser la empresa del usuario y la dueña de la orden |
| `amount` | Debe ser mayor que cero e igual al total de la orden. La comparación es exacta, sin tolerancia |
| `paymentMethod` | `BANK_TRANSFER`, `CREDIT_CARD`, `DEBIT_CARD` o `CASH` |

### Orden de las comprobaciones

1. Falta `orderId` o `companyId`: 400.
2. El usuario no es dueño de la empresa del cuerpo (por ejemplo, un distribuidor): 403, sin cuerpo.
3. La orden no existe o pertenece a otra empresa: 404 con código `FUELORDER_NOT_FOUND`. No se distingue un caso del otro.
4. El importe falta, no es positivo o no coincide con el total de la orden: 400 con `VALIDATION_ERROR`.
5. La orden ya tiene un pago: 409 con código `PAYMENT_CONFLICT`.

Las comprobaciones de presencia van antes de la autorización, así que un cuerpo sin `companyId` responde 400 y no 403.

El servicio no revisa el estado de la orden: se puede registrar un pago para una orden cancelada. La regla de un pago por orden la aplica el servicio al buscar por orden, no una restricción de la base de datos.

### Respuesta

El 201 devuelve el pago en estado `PENDING`, con el cuerpo descrito arriba.

| Código | Cuándo |
|---|---|
| 201 | Pago registrado en estado `PENDING` |
| 400 | Falta la orden o la empresa, o el importe no coincide con el total |
| 401 | Sin autenticar (regla general de seguridad de la aplicación) |
| 403 | La empresa del cuerpo no pertenece al usuario |
| 404 | La orden no existe o no pertenece a la empresa indicada |
| 409 | La orden ya tiene un pago |

## Confirmar un pago

`POST /api/payments/{paymentId}/complete` confirma el pago con la referencia de la transacción.

```json
{"transactionReference":"ref-1"}
```

`transactionReference` no se valida: un cuerpo `{}` también se acepta y deja la referencia vacía.

### Quién puede

La empresa compradora del pago o el distribuidor de la orden. Si el pago no existe o el usuario no es ninguno de los dos, responde 404 sin cuerpo.

### Efectos

- El pago pasa a `COMPLETED`, guarda la referencia y fija `paidAt` con la hora del servidor.
- El módulo de pagos publica el evento `payment.completed.v1` con `paymentId`, `orderId` y `amount`. El módulo de órdenes reacciona a ese evento y marca la orden como `PAID` dentro de la misma transacción. El pago no escribe directamente en la orden.
- La confirmación no comprueba el estado previo del pago. Confirmar un pago ya confirmado responde 200, sigue en `COMPLETED` y sobrescribe `transactionReference` y `paidAt`. Confirmar un pago reembolsado también se acepta y lo devuelve a `COMPLETED`.
- Si la orden fue cancelada, la orden rechaza el pago con una excepción interna que no tiene un mapeo propio y la respuesta es 500, no 409.

### Respuesta

```json
{"id":9,"orderId":30,"companyId":4,"amount":50.0,"status":"COMPLETED","paymentMethod":"CASH","transactionReference":"ref-1","paidAt":"2026-10-02T12:05:00"}
```

| Código | Cuándo |
|---|---|
| 200 | Pago confirmado y orden marcada como pagada |
| 401 | Sin autenticar (regla general de seguridad de la aplicación) |
| 404 | El pago no existe o el usuario no puede operarlo (sin cuerpo) |
| 500 | La orden está cancelada y no puede marcarse como pagada |

## Reembolsar un pago

`POST /api/payments/{paymentId}/refund` no lleva cuerpo.

### Quién puede

La empresa compradora del pago o el distribuidor de la orden. Si el pago no existe o el usuario no es ninguno de los dos, responde 404 sin cuerpo.

### Reglas

| Estado actual del pago | Resultado |
|---|---|
| `COMPLETED` | Pasa a `REFUNDED`, responde 200 |
| `REFUNDED` | Responde 200 con el pago tal como está |
| `PENDING` o `FAILED` | 409 con código `PAYMENT_CONFLICT` |

Repetir un reembolso es idempotente por estado: el segundo intento devuelve el mismo pago en `REFUNDED`.

El reembolso solo cambia el estado del pago. No guarda motivo ni fecha, no devuelve la orden a un estado anterior (una orden `PAID` sigue `PAID`) y no llama a ninguna pasarela de pagos.

### Respuesta

El 200 devuelve el pago con `status` en `REFUNDED`.

| Código | Cuándo |
|---|---|
| 200 | Pago reembolsado, o ya lo estaba |
| 401 | Sin autenticar (regla general de seguridad de la aplicación) |
| 404 | El pago no existe o el usuario no puede operarlo (sin cuerpo) |
| 409 | El pago no está completado |

## Consultar pagos

Las cuatro consultas devuelven el cuerpo descrito en "Cómo es un pago".

### `GET /api/payments/{paymentId}`

Devuelve un pago. Lo ve la empresa compradora del pago o el distribuidor de la orden. Si no existe o el usuario no puede verlo, responde 404 sin cuerpo.

### `GET /api/payments/order/{orderId}`

Devuelve el pago asociado a la orden, con la misma regla de visibilidad. Responde 404 sin cuerpo si la orden no tiene pago o si el usuario no puede verlo.

### `GET /api/payments/company/{companyId}`

Devuelve una lista con los pagos de la empresa. Solo puede consultarla la empresa compradora propietaria: otro usuario recibe 403.

### `GET /api/payments`

Devuelve todos los pagos de la plataforma. Exige la autoridad `ROLE_ADMIN`; sin ella responde 403. Las pruebas la ejercen con un comprador y con un distribuidor y ambos reciben 403. El registro público solo acepta cuentas de comprador y de distribuidor (el servicio de alta rechaza `ROLE_ADMIN`), así que en la práctica la ruta responde 403 salvo que exista un usuario con esa autoridad creado por otro medio. No hay prueba con un usuario administrador.

### Respuestas

| Código | Cuándo |
|---|---|
| 200 | Pago o lista devuelta |
| 401 | Sin autenticar (regla general de seguridad de la aplicación) |
| 403 | `company/{companyId}`: la empresa no es del usuario. `GET /api/payments`: sin `ROLE_ADMIN` |
| 404 | `{paymentId}` y `order/{orderId}`: no existe o no es visible para el usuario (sin cuerpo) |

## Pruebas que lo verifican

### `PaymentCharacterizationTest` (T23-A)

Prueba de integración con `MockMvc` y base H2 en memoria que recorre las rutas con usuarios comprador y distribuidor. Sus comentarios marcan como `current-behavior` lo que hoy hace el sistema aunque no sea lo ideal.

- Registro: crea un pago `PENDING` y rechaza un duplicado con 409; importe distinto del total (49.99 contra 50.0) da 400; orden inexistente u orden de otra empresa da 404; un distribuidor que registra el pago de otra empresa recibe 403; un cuerpo sin `companyId` da 400; una orden cancelada admite el registro del pago.
- Confirmación: deja el pago `COMPLETED` con su referencia y la orden `PAID`; repetirla conserva `COMPLETED` y sobrescribe la referencia; confirmar un pago reembolsado se acepta; un cuerpo `{}` se acepta; confirmar el pago de una orden cancelada da 500.
- Reembolso: un pago `PENDING` da 409; uno completado pasa a `REFUNDED`, repetir el reembolso da 200 con `REFUNDED` y la orden sigue `PAID`.
- Acceso: el distribuidor de la orden puede confirmar y reembolsar; un comprador ajeno recibe 404 al confirmar, reembolsar y consultar por id, y un distribuidor ajeno recibe 404 al consultar por orden; comprador y distribuidor leen el pago por id, el distribuidor lo lee por orden y el comprador lo ve en el listado de su empresa.
- Listado general: `GET /api/payments` da 403 a un comprador y a un distribuidor.

### `PaymentOrderDecouplingTest` (T23-B)

Prueba de servicio con base H2 en memoria, sin pasar por HTTP.

- Solo un pago completado se reembolsa: un reembolso sobre `PENDING` falla, sobre `COMPLETED` da `REFUNDED` y repetirlo tiene éxito.
- Confirmar un pago deja la orden `PAID` y registra la publicación `payment.completed.v1` para ese pago.
- Registrar un pago deja la orden en `PENDING` y no publica ningún evento.

### `ProviderPaymentsTest`

Verifica la consulta del distribuidor. Está descrita en [provider-payments.md](provider-payments.md).

## Qué no tiene prueba directa

Estas afirmaciones salen del código, pero ninguna prueba las ejerce:

- El 401 de las rutas de pagos, que depende de la regla general `anyRequest().authenticated()`.
- El 403 de `GET /api/payments/company/{companyId}` con una empresa ajena.
- Importe ausente, cero o negativo al registrar, y `paymentMethod` ausente o con un valor desconocido.
- La lista vacía de `GET /api/payments/company/{companyId}` y el 404 de consultar un pago o una orden que no existen (las pruebas cubren el 404 de un usuario ajeno).
- El reembolso de un pago `FAILED`, que además no se alcanza por la API.
- Cuántos eventos `payment.completed.v1` publica una confirmación repetida: el servicio publica uno en cada llamada, pero ninguna prueba los cuenta.
- El estado del pago después del 500 por orden cancelada.
- El contenido del cuerpo de los errores: las pruebas de pagos comprueban códigos de estado.

## Notas

- Estas rutas no usan llave de idempotencia (no hay ninguna en el módulo de pagos). El único comportamiento idempotente verificado es el del reembolso, descrito arriba.
- Los ejemplos JSON son ilustrativos: los identificadores y las horas no vienen de una ejecución real.
- Las comprobaciones de este documento se hicieron sobre el código de `main` y sus pruebas. No se ejecutó ningún endpoint contra un entorno desplegado y no se ejecutaron las pruebas para escribirlo.
