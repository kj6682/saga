package com.example.order.saga;

import com.example.order.config.RabbitConfig;
import com.example.order.domain.Order;
import com.example.order.domain.OrderItem;
import com.example.order.domain.OrderItemStatus;
import com.example.order.domain.OrderStatus;
import com.example.order.dto.CompensateItemMessage;
import com.example.order.dto.ReservationResponseMessage;
import com.example.order.repository.OrderRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class OrderSagaOrchestrator {

    private final OrderRepository orderRepository;
    private final RabbitTemplate rabbitTemplate;

    public OrderSagaOrchestrator(OrderRepository orderRepository, RabbitTemplate rabbitTemplate) {
        this.orderRepository = orderRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(queues = RabbitConfig.RESPONSE_QUEUE)
    @Transactional
    public synchronized void handleReservationResponse(ReservationResponseMessage response) {
        System.out.println("SAGA LOG: Received reservation response for Order: " + response.getOrderId() +
                           ", Item: " + response.getItemId() + ", Success: " + response.isSuccess());

        Order order = orderRepository.findById(response.getOrderId()).orElse(null);
        if (order == null) {
            System.err.println("Order not found: " + response.getOrderId());
            return;
        }

        // Update the state of the specific item
        boolean found = false;
        for (OrderItem item : order.getItems()) {
            if (item.getId().equals(response.getItemId())) {
                if (response.isSuccess()) {
                    item.setStatus(OrderItemStatus.RESERVED);
                } else {
                    item.setStatus(OrderItemStatus.FAILED);
                }
                found = true;
                break;
            }
        }

        if (!found) {
            System.err.println("OrderItem not found in order: " + response.getItemId());
            return;
        }

        orderRepository.saveAndFlush(order);

        // Check if all items are resolved
        boolean allResolved = true;
        boolean anyFailed = false;

        for (OrderItem item : order.getItems()) {
            if (item.getStatus() == OrderItemStatus.PENDING) {
                allResolved = false;
            }
            if (item.getStatus() == OrderItemStatus.FAILED) {
                anyFailed = true;
            }
        }

        if (allResolved) {
            if (!anyFailed) {
                // Happy path: Confirmed!
                order.setStatus(OrderStatus.CONFIRMED);
                orderRepository.save(order);
                System.out.println("SAGA LOG: Order " + order.getId() + " is now CONFIRMED! All items reserved successfully.");
            } else {
                // Failure path: Trigger compensation!
                order.setStatus(OrderStatus.CANCELLED);
                orderRepository.save(order);
                System.out.println("SAGA LOG: Order " + order.getId() + " is CANCELLED! One or more items failed. Triggering compensation...");

                for (OrderItem item : order.getItems()) {
                    if (item.getStatus() == OrderItemStatus.RESERVED) {
                        System.out.println("SAGA LOG: Compensating item " + item.getId() + " - " + item.getCakeType() + " x" + item.getQuantity());
                        item.setStatus(OrderItemStatus.COMPENSATED);
                        
                        CompensateItemMessage compensateMsg = new CompensateItemMessage(
                            order.getId(),
                            item.getId(),
                            item.getCakeType(),
                            item.getQuantity()
                        );
                        
                        rabbitTemplate.convertAndSend(
                            RabbitConfig.EXCHANGE_NAME,
                            "order.item.compensate",
                            compensateMsg
                        );
                    }
                }
                orderRepository.save(order);
            }
        }
    }
}
