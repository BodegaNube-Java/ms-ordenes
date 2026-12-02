# ms-ordenes

Microservicio de órdenes de BodegaNube. Crea y consulta las órdenes de venta y controla que un mismo pedido no se registre dos veces.

Este servicio **no consulta a ms-inventario**. La reserva de stock y la notificación a picking las orquesta la función Lambda `lambda-bodeganube-webhook`, que es quien llama a `ms-ordenes` cuando el stock ya fue reservado.

---

## Tecnologías

- Java 21
- Spring Boot 4.1.1 (Spring Web MVC, Spring Data JPA, Bean Validation, Actuator)
- PostgreSQL 16 (base de datos relacional)
- Flyway (migraciones del esquema)
- Lombok
- Maven

---

## Arquitectura en capas

El proyecto sigue una arquitectura **Controller – Service – Repository**, con modelos y DTO separados:

| Paquete | Responsabilidad |
|---|---|
| `controller` | `OrdenController`: expone la API REST en `/api/v1/ordenes`. |
| `service` | `OrdenService`: aplica la regla de deduplicación y el estado inicial de la orden. |
| `repository` | `OrdenRepository`: acceso a PostgreSQL con Spring Data JPA. |
| `model` | Entidades `Orden` e `ItemOrden`, mapeadas a las tablas. |
| `dto` | Objetos de transferencia (`OrdenCreateRequestDto`, `OrdenResponseDto`, `ItemOrdenDto`, `ReservaStockRequestDto`). |
| `exception` | `GlobalExceptionHandler` (`@RestControllerAdvice`) que traduce errores de validación, JSON inválido y errores internos a respuestas JSON uniformes. |

> **Pendiente:** `OrdenController` recibe y devuelve directamente la entidad `Orden`, y no los DTO. Los DTO están creados pero no se usan todavía.

---

## Endpoints

Base: `/api/v1/ordenes`

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| `POST` | `/api/v1/ordenes` | Crea una orden. Si ya existe una orden con el mismo `codigoPedido` y `comercioId`, devuelve la existente. | `201` orden creada · `200` ya existía · `400` datos inválidos |
| `GET` | `/api/v1/ordenes` | Lista todas las órdenes. | `200` |
| `GET` | `/api/v1/ordenes/{id}` | Obtiene una orden por su id. | `200` · `404` si no existe |
| `GET` | `/api/v1/ordenes/disponibles` | Lista las órdenes con estado `LISTA_PARA_PICKING`. | `200` |

### Deduplicación

El par `codigoPedido` + `comercioId` es único (restricción `uk_codigo_pedido` en la tabla `ordenes`). Al recibir un `POST` repetido, el servicio no crea una segunda orden: responde `200` con la orden que ya existía. Por eso la Lambda distingue entre `201` (orden nueva) y `200` (ya existía), y ambos casos se consideran correctos.

Esto también se cumple con dos `POST` iguales **al mismo tiempo** (SQS puede entregar un mensaje duplicado): el segundo choca con la restricción única, el servicio captura el error y responde `200` con la orden que creó el primero, en vez de un `500`.

### Estados

| Estado | Significado |
|---|---|
| `LISTA_PARA_PICKING` | Estado inicial de toda orden creada. Está disponible para que picking la tome. |

> El comentario de la entidad menciona `PENDIENTE_STOCK`, pero el código no lo usa. Hay que eliminarlo del comentario o implementarlo.

---

## Ejemplo de creación

```bash
curl -i -X POST http://localhost:8082/api/v1/ordenes \
  -H "Content-Type: application/json" \
  -d '{
        "id": "<uuid-opcional>",
        "codigoPedido": "PED-1001",
        "comercioId": "COM-01",
        "items": [
          { "productoId": "<uuid-del-producto>", "cantidad": 2 }
        ]
      }'
```

El cuerpo se valida con `OrdenCreateRequestDto`: `codigoPedido`, `comercioId` e `items` son obligatorios, y cada ítem necesita `productoId` y una `cantidad` de al menos 1. Si falta algo, responde `400`.

La respuesta (`OrdenResponseDto`) trae `id`, `codigoPedido`, `comercioId`, `estado`, `numeroSeguimiento`, `items` y `createdAt`. El `estado` inicial es `LISTA_PARA_PICKING`.

**El campo `id` es opcional.** La Lambda envía el mismo `ordenId` con que reservó el stock en ms-inventario, así la orden, la reserva y picking comparten un solo id, y el descuento de stock (`PATCH /api/v1/inventario/{productoId}/descuento`) funciona con el id de la orden. Debe ser un UUID (si no, responde `400`). Si no viene, el servicio genera uno.

---

## Base de datos

El esquema lo crea Flyway con `src/main/resources/db/migration/V1__init_schema.sql`:

- Tabla `ordenes`, con la restricción única `uk_codigo_pedido` sobre `(codigo_pedido, comercio_id)`.
- Tabla `item_orden`, con los ítems de cada orden.

Hibernate está configurado con `ddl-auto=validate`: solo verifica que las entidades coincidan con el esquema y no lo modifica.

---

## Configuración

| Variable | Valor por defecto | Descripción |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://127.0.0.1:5432/ms_ordenes` | URL JDBC de PostgreSQL. |
| `DB_USER` | `postgres` | Usuario de la base. |
| `DB_PASSWORD` | sin valor | Contraseña de la base, si no se usa el secret. |
| `ordenes_db_password` | (Docker secret) | En Swarm, la contraseña se lee desde `/run/secrets/ordenes_db_password` mediante `spring.config.import=optional:configtree:/run/secrets/`. |

El puerto del servicio es `8082`.

La configuración se toma de este orden: variables de entorno, archivo `.env` (solo en local) y secrets de `/run/secrets/` (en Swarm).

---

## Ejecución local

1. Levantar PostgreSQL con el compose local. Crea la base `ordenes_db` desde `init-db.sql`:

   ```bash
   export DB_USER=postgres DB_PASSWORD=postgres
   docker compose -f docker-compose.local.yml up -d
   ```

2. Apuntar el servicio a esa base, porque el valor por defecto usa `ms_ordenes`:

   ```bash
   export DB_URL=jdbc:postgresql://127.0.0.1:5432/ordenes_db
   ./mvnw spring-boot:run
   ```

3. Verificar que el servicio está arriba:

   ```bash
   curl http://localhost:8082/actuator/health
   ```

El `docker-compose.yml` de la raíz levanta solo el contenedor de `ms-ordenes` y no incluye base de datos.

---

## Despliegue con Docker

El `Dockerfile` usa una etapa de build con Maven y una imagen final `eclipse-temurin:21-jre-alpine`. El contenedor corre con un usuario no root (`app`) y expone el puerto `8082`.

---

## Despliegue en Docker Swarm

El stack `bodeganube-ordenes` se despliega con `docker-stack.yml`, que define `ms-ordenes` y su base `postgres` (`ms_ordenes`). La contraseña de la base viene del secret `ordenes_db_password`. El script `scripts/swarm.sh` administra el clúster y el servicio.

### 1. Inicializar el clúster

En el primer nodo, que será el **manager** inicial:

```bash
./scripts/swarm.sh init 10.0.1.10        # IP privada del nodo
```

### 2. Añadir nodos

En el manager, obtener el comando de unión:

```bash
./scripts/swarm.sh token worker          # o: ./scripts/swarm.sh token manager
```

Ejecutar el comando que imprime en cada nodo nuevo. Para alta disponibilidad del plano de control, usar **3 managers**: con 2 no hay quórum real. Verificar los nodos con:

```bash
docker node ls
```

Puertos que deben estar abiertos entre nodos: `2377/tcp` (gestión), `7946/tcp+udp` (comunicación de nodos) y `4789/udp` (red overlay).

### 3. Secrets y despliegue

```bash
./scripts/swarm.sh secrets               # crea los Docker secrets que falten (ordenes_db_password)
./scripts/swarm.sh deploy <imagen:tag>   # despliega o actualiza el stack
./scripts/swarm.sh status                # nodos, servicios y tareas
```

### 4. Escalar y revertir

```bash
./scripts/swarm.sh scale 3               # ajusta las réplicas de ms-ordenes
./scripts/swarm.sh rollback              # vuelve a la versión anterior
```

---

## Observabilidad

Actuator expone `health` e `info`, con sondas de liveness y readiness habilitadas.

---

## Limitaciones conocidas

- **Sin autenticación.** El servicio no valida JWT. El `@CrossOrigin(origins = "*")` del controlador permite cualquier origen. La validación de acceso queda pendiente en el API Gateway.
- **Entidades en los `GET`.** El `POST` ya usa DTO, pero los `GET` todavía devuelven la entidad `Orden`. La referencia de vuelta de `ItemOrden` está marcada con `@JsonBackReference`, así que la serialización no entra en bucle.
- **Sin base administrada.** En Swarm, PostgreSQL corre dentro del stack, no en RDS.
