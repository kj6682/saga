# Saga Pattern Implementation with Spring Boot and RabbitMQ

This document outlines the design and implementation of a Choreography-based Saga pattern (specifically, a localized Orchestrator in the `order` service) to manage transactions across two services:
1. `order` service: Handles order creation and coordinates the transaction.
2. `cake-store` service: Manages cake inventory.

When a customer places an order with multiple items, the `order` service splits the order and emits a message for each item. The `cake-store` service attempts to reserve stock for each item. If all items are successfully reserved, the order is confirmed. If any item reservation fails, the order is cancelled, and compensating messages are sent to release stock for any items that were successfully reserved.

---

## Proposed Architecture

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant OrderService as Order Service
    participant RabbitMQ
    participant CakeStore as Cake Store Service

    Note over Customer, CakeStore: Scenario 1: Successful Order (Happy Path)
    Customer->>OrderService: POST /orders (Chocolate x2, Strawberry x1)
    OrderService->>OrderService: Create Order (PENDING)
    OrderService->>RabbitMQ: Publish Reserve Chocolate x2 (order.item.reserve)
    OrderService->>RabbitMQ: Publish Reserve Strawberry x1 (order.item.reserve)
    RabbitMQ->>CakeStore: Consume Reserve Chocolate x2
    CakeStore->>CakeStore: Reserve Stock (5 -> 3)
    CakeStore->>RabbitMQ: Publish Reserved Success (cake-store.item.reserved)
    RabbitMQ->>CakeStore: Consume Reserve Strawberry x1
    CakeStore->>CakeStore: Reserve Stock (3 -> 2)
    CakeStore->>RabbitMQ: Publish Reserved Success (cake-store.item.reserved)
    RabbitMQ->>OrderService: Consume Success (Chocolate)
    RabbitMQ->>OrderService: Consume Success (Strawberry)
    OrderService->>OrderService: Order Status -> CONFIRMED

    Note over Customer, CakeStore: Scenario 2: Failed Order (Compensation Path)
    Customer->>OrderService: POST /orders (Chocolate x1, Vanilla x10 [Out of stock])
    OrderService->>OrderService: Create Order (PENDING)
    OrderService->>RabbitMQ: Publish Reserve Chocolate x1 (order.item.reserve)
    OrderService->>RabbitMQ: Publish Reserve Vanilla x10 (order.item.reserve)
    RabbitMQ->>CakeStore: Consume Reserve Chocolate x1
    CakeStore->>CakeStore: Reserve Stock (3 -> 2)
    CakeStore->>RabbitMQ: Publish Reserved Success (cake-store.item.reserved)
    RabbitMQ->>CakeStore: Consume Reserve Vanilla x10
    CakeStore->>CakeStore: Reserve Stock Failed (Insufficient Stock)
    CakeStore->>RabbitMQ: Publish Reserved Failed (cake-store.item.reserved)
    RabbitMQ->>OrderService: Consume Success (Chocolate)
    RabbitMQ->>OrderService: Consume Failed (Vanilla)
    OrderService->>OrderService: Order Status -> CANCELLED
    OrderService->>RabbitMQ: Publish Compensate Chocolate x1 (order.item.compensate)
    RabbitMQ->>CakeStore: Consume Compensate Chocolate x1
    CakeStore->>CakeStore: Release Stock (2 -> 3)
```

---

## User Review Required

> [!IMPORTANT]
> - **In-Memory Database**: For the sake of minimalism, we will use H2 in-memory databases for both services. This means data will reset when the services are restarted, which is ideal for a clean demo.
> - **Choreographed/Local Orchestration**: We will implement the Saga logic inside the `order` service itself. While a dedicated orchestrator service can be used for larger architectures, orchestrating directly inside the initiating service is clean, minimalist, and perfectly fits this two-service requirement.
> - **Preloaded Stock**: The `cake-store` service will be prepopulated with a fixed inventory at startup:
>   - `CHOCOLATE`: 5 available
>   - `STRAWBERRY`: 3 available
>   - `VANILLA`: 0 available (guaranteed failure for testing)

---

## Open Questions

No open questions. The requirements are clear and can be implemented with standard Spring Boot and RabbitMQ features.

---

## Proposed Changes

### Root Configurations

#### [NEW] [docker-compose.yml](file:///Users/luigi/projects/kj6682/saga/docker-compose.yml)
Contains the definition of a RabbitMQ container with the management plugin.

---

### Order Service (`order`)

#### [NEW] [pom.xml](file:///Users/luigi/projects/kj6682/saga/order/pom.xml)
Spring Boot dependencies including `spring-boot-starter-amqp`, `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, and `h2`.

#### [NEW] [application.properties](file:///Users/luigi/projects/kj6682/saga/order/src/main/resources/application.properties)
Configures server port (`8081`), RabbitMQ connection, and H2 database settings.

#### [NEW] [RabbitConfig.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/config/RabbitConfig.java)
Defines RabbitMQ queues, exchanges, and bindings for `order` service:
- Queue: `order-response-queue`
- Exchange: `saga.exchange`
- Routing keys setup.
- Configures JSON serialization for RabbitMQ messages.

#### [NEW] [Entities](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/domain/)
- [Order.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/domain/Order.java): Contains `id`, `status` (`PENDING`, `CONFIRMED`, `CANCELLED`), and list of `OrderItem`s.
- [OrderItem.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/domain/OrderItem.java): Contains `id`, `cakeType`, `quantity`, and `status` (`PENDING`, `RESERVED`, `FAILED`, `COMPENSATED`).

#### [NEW] [OrderController.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/controller/OrderController.java)
Endpoints:
- `POST /orders` - Place a new order.
- `GET /orders/{id}` - Retrieve order status.
- `GET /orders` - List all orders.

#### [NEW] [OrderSagaOrchestrator.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/saga/OrderSagaOrchestrator.java)
Handles the flow:
- Processes incoming reservation responses from the `cake-store` service.
- If all items in an order are resolved:
  - If all successfully reserved: Mark order as `CONFIRMED`.
  - If any failed: Mark order as `CANCELLED`, change failed item status, and publish compensation messages for all already reserved items.

---

### Cake Store Service (`cake-store`)

#### [NEW] [pom.xml](file:///Users/luigi/projects/kj6682/saga/cake-store/pom.xml)
Spring Boot dependencies similar to the `order` service.

#### [NEW] [application.properties](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/resources/application.properties)
Configures server port (`8082`), RabbitMQ connection, and H2 database.

#### [NEW] [RabbitConfig.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/config/RabbitConfig.java)
Defines RabbitMQ queues, exchanges, and bindings for `cake-store` service:
- Queue: `cake-store-reserve-queue` (routing key: `order.item.reserve`)
- Queue: `cake-store-compensate-queue` (routing key: `order.item.compensate`)

#### [NEW] [CakeStock.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/domain/CakeStock.java)
Entity representing cake stock. Prepopulated with:
- CHOCOLATE: 5
- STRAWBERRY: 3
- VANILLA: 0

#### [NEW] [CakeStoreController.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/controller/CakeStoreController.java)
Endpoints:
- `GET /cakes` - Retrieve current stock levels for testing/verification.

#### [NEW] [SagaListeners.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/listener/SagaListeners.java)
Listens for:
- `order.item.reserve` message: reserves stock or fails, then emits status.
- `order.item.compensate` message: releases stock back into inventory.

---

## Verification Plan

### Setup
1. Run RabbitMQ via Docker Compose:
   ```bash
   docker-compose up -d
   ```
2. Start both Spring Boot applications.
3. Verify RabbitMQ is running and queues are bound.

### Happy Path Test Case
Create an order for:
- 2 Chocolate Cakes
- 1 Strawberry Cake

```bash
curl -X POST http://localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '[{"cakeType": "CHOCOLATE", "quantity": 2}, {"cakeType": "STRAWBERRY", "quantity": 1}]'
```
Verify:
- The order returns with state `PENDING` initially.
- After a moment, `GET /orders/{orderId}` shows state `CONFIRMED`.
- `GET http://localhost:8082/cakes` shows:
  - Chocolate: 3 remaining (started at 5)
  - Strawberry: 2 remaining (started at 3)

### Compensation Test Case
Create an order for:
- 1 Chocolate Cake (valid)
- 1 Vanilla Cake (out of stock, count is 0)

```bash
curl -X POST http://localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '[{"cakeType": "CHOCOLATE", "quantity": 1}, {"cakeType": "VANILLA", "quantity": 1}]'
```
Verify:
- The order status transitions from `PENDING` to `CANCELLED`.
- The chocolate cake reservation is compensated (released).
- `GET http://localhost:8082/cakes` shows Chocolate stock is still 3 (was reserved to 2, then released back to 3).
- `GET /orders/{orderId}` shows order status as `CANCELLED`, with Chocolate marked as `COMPENSATED` and Vanilla marked as `FAILED`.
