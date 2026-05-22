# Walkthrough: Saga Pattern Implementation with Spring Boot and RabbitMQ

We have successfully implemented and verified a minimalist Choreography-based Saga pattern (orchestrated locally within the `order` service) to coordinate transactions across two Spring Boot services using RabbitMQ.

---

## Codebase Overview

Here are the key files created in this project:

### Root Configurations
* [docker-compose.yml](file:///Users/luigi/projects/kj6682/saga/docker-compose.yml): Runs the RabbitMQ container with the management console.

### Order Service (`order`)
* [pom.xml (order)](file:///Users/luigi/projects/kj6682/saga/order/pom.xml): Maven configuration for the Order service.
* [application.properties (order)](file:///Users/luigi/projects/kj6682/saga/order/src/main/resources/application.properties): Configures port `8081`, H2 database `orderdb`, and RabbitMQ connections.
* [OrderApplication.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/OrderApplication.java): Spring Boot application entrypoint.
* [RabbitConfig.java (order)](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/config/RabbitConfig.java): Declares the `saga.exchange` and binds the response queue.
* [Order.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/domain/Order.java): JPA Entity representing an Order (with status `PENDING`, `CONFIRMED`, or `CANCELLED`).
* [OrderItem.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/domain/OrderItem.java): JPA Entity representing a single cake item in an Order.
* [OrderService.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/service/OrderService.java): Creates the initial `PENDING` order state and publishes separate `ReserveItemMessage` instances per order item.
* [OrderController.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/controller/OrderController.java): REST endpoints for placing/viewing orders.
* [OrderSagaOrchestrator.java](file:///Users/luigi/projects/kj6682/saga/order/src/main/java/com/example/order/saga/OrderSagaOrchestrator.java): Saga orchestrator listener. Evaluates incoming reservation status updates and issues compensation events if any item fails.

### Cake Store Service (`cake-store`)
* [pom.xml (cake-store)](file:///Users/luigi/projects/kj6682/saga/cake-store/pom.xml): Maven configuration for the Cake Store service.
* [application.properties (cake-store)](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/resources/application.properties): Configures port `8082`, H2 database `cakedb`, and RabbitMQ connections.
* [CakeStoreApplication.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/CakeStoreApplication.java): Spring Boot application entrypoint.
* [RabbitConfig.java (cake-store)](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/config/RabbitConfig.java): Declares the queues and routing keys for reserve and compensate requests.
* [CakeStock.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/domain/CakeStock.java): JPA Entity representing cake stock.
* [DataInitializer.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/config/DataInitializer.java): Seeds the initial inventory data at startup:
  * `CHOCOLATE`: 5 available
  * `STRAWBERRY`: 3 available
  * `VANILLA`: 0 available (fails immediately)
* [SagaListeners.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/listener/SagaListeners.java): Processes stock reservation requests (deducting stock) and compensation requests (adding stock back).
* [CakeStoreController.java](file:///Users/luigi/projects/kj6682/saga/cake-store/src/main/java/com/example/cake_store/controller/CakeStoreController.java): REST endpoints to inspect stock levels.

---

## How to Run

1. **Spin up RabbitMQ:**
   ```bash
   docker-compose up -d
   ```
2. **Start the Cake Store Service (runs on port 8082):**
   ```bash
   cd cake-store
   mvn spring-boot:run
   ```
3. **Start the Order Service (runs on port 8081):**
   ```bash
   cd order
   mvn spring-boot:run
   ```

---

## Execution Logs Analysis

Below is the step-by-step trace of how the Saga patterns handled both happy-path and failing transactions during our verification.

### Flow 1: Happy Path (All items successfully reserved)

We submitted a request for **2 Chocolate Cakes** and **1 Strawberry Cake**:
```bash
curl -X POST http://localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '[{"cakeType": "CHOCOLATE", "quantity": 2}, {"cakeType": "STRAWBERRY", "quantity": 1}]'
```

Here is how the saga executed across the services:

1. **Order Service** saved the order as `PENDING` and emitted two separate messages:
   ```text
   SAGA LOG: Emitting reserve request for Item ID b57bfbc6-e11e-4030-99a5-f0ecf140c26b - CHOCOLATE x2
   SAGA LOG: Emitting reserve request for Item ID 0c3b87e2-085e-42fb-a170-639b098ef967 - STRAWBERRY x1
   ```
2. **Cake Store Service** consumed these messages, reserved the stock, and updated the inventory (Chocolate went from 5 to 3, Strawberry went from 3 to 2):
   ```text
   SAGA LOG: Received reserve request for Item ID b57bfbc6-e11e-4030-99a5-f0ecf140c26b (CHOCOLATE x2)
   SAGA LOG: Reserved stock successfully. Remaining CHOCOLATE: 3

   SAGA LOG: Received reserve request for Item ID 0c3b87e2-085e-42fb-a170-639b098ef967 (STRAWBERRY x1)
   SAGA LOG: Reserved stock successfully. Remaining STRAWBERRY: 2
   ```
3. **Order Service** received the success responses and completed the Saga:
   ```text
   SAGA LOG: Received reservation response for Order: a348502b-9173-478c-b9fc-82a6505ba37d, Item: b57bfbc6-e11e-4030-99a5-f0ecf140c26b, Success: true
   SAGA LOG: Received reservation response for Order: a348502b-9173-478c-b9fc-82a6505ba37d, Item: 0c3b87e2-085e-42fb-a170-639b098ef967, Success: true
   SAGA LOG: Order a348502b-9173-478c-b9fc-82a6505ba37d is now CONFIRMED! All items reserved successfully.
   ```

At this stage, querying the order status returned `CONFIRMED`:
```json
{"id":"a348502b-9173-478c-b9fc-82a6505ba37d","status":"CONFIRMED","items":[{"id":"b57bfbc6-e11e-4030-99a5-f0ecf140c26b","cakeType":"CHOCOLATE","quantity":2,"status":"RESERVED"},{"id":"0c3b87e2-085e-42fb-a170-639b098ef967","cakeType":"STRAWBERRY","quantity":1,"status":"RESERVED"}]}
```

---

### Flow 2: Failure and Compensation (One item fails)

We placed an order containing **1 Chocolate Cake** (valid) and **1 Vanilla Cake** (out of stock):
```bash
curl -X POST http://localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '[{"cakeType": "CHOCOLATE", "quantity": 1}, {"cakeType": "VANILLA", "quantity": 1}]'
```

The Saga successfully ran its rollback mechanism:

1. **Order Service** stored the order as `PENDING` and emitted the item reservation requests:
   ```text
   SAGA LOG: Emitting reserve request for Item ID d8b948b2-6aae-4e5e-a855-7e35602ce093 - CHOCOLATE x1
   SAGA LOG: Emitting reserve request for Item ID 5588c5c0-335b-4f14-aad9-1874d6e335f0 - VANILLA x1
   ```
2. **Cake Store Service** processed the Chocolate cake reservation successfully, decrementing stock (3 -> 2). However, it failed the Vanilla cake reservation because stock was `0`:
   ```text
   SAGA LOG: Received reserve request for Item ID d8b948b2-6aae-4e5e-a855-7e35602ce093 (CHOCOLATE x1)
   SAGA LOG: Reserved stock successfully. Remaining CHOCOLATE: 2

   SAGA LOG: Received reserve request for Item ID 5588c5c0-335b-4f14-aad9-1874d6e335f0 (VANILLA x1)
   ```
   *(It replied with a failure response to the order service for the Vanilla item).*
3. **Order Service** received both responses. Realizing that the Vanilla item failed, it cancelled the transaction and issued a compensating message for the already reserved Chocolate item:
   ```text
   SAGA LOG: Received reservation response for Order: 552ea69b-6ed5-4826-acf9-6b11ee360500, Item: d8b948b2-6aae-4e5e-a855-7e35602ce093, Success: true
   SAGA LOG: Received reservation response for Order: 552ea69b-6ed5-4826-acf9-6b11ee360500, Item: 5588c5c0-335b-4f14-aad9-1874d6e335f0, Success: false
   SAGA LOG: Order 552ea69b-6ed5-4826-acf9-6b11ee360500 is CANCELLED! One or more items failed. Triggering compensation...
   SAGA LOG: Compensating item d8b948b2-6aae-4e5e-a855-7e35602ce093 - CHOCOLATE x1
   ```
4. **Cake Store Service** consumed the compensating message and released the reserved Chocolate stock, restoring the inventory level back to `3`:
   ```text
   SAGA LOG: Received COMPENSATE request for Item ID d8b948b2-6aae-4e5e-a855-7e35602ce093 (CHOCOLATE x1)
   SAGA LOG: Compensated stock successfully. Restored CHOCOLATE by 1. New available quantity: 3
   ```

At the end of this flow:
* Querying the order status showed `CANCELLED`, with Chocolate marked as `COMPENSATED` and Vanilla marked as `FAILED`:
  ```json
  {"id":"552ea69b-6ed5-4826-acf9-6b11ee360500","status":"CANCELLED","items":[{"id":"d8b948b2-6aae-4e5e-a855-7e35602ce093","cakeType":"CHOCOLATE","quantity":1,"status":"COMPENSATED"},{"id":"5588c5c0-335b-4f14-aad9-1874d6e335f0","cakeType":"VANILLA","quantity":1,"status":"FAILED"}]}
  ```
* Stock levels returned to their original pre-transaction state:
  ```json
  [{"cakeType":"CHOCOLATE","availableQuantity":3},{"cakeType":"STRAWBERRY","availableQuantity":2},{"cakeType":"VANILLA","availableQuantity":0}]
  ```
