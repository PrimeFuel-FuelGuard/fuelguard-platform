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
