package com.example.order.service;

import com.example.order.config.RabbitConfig;
import com.example.order.domain.Order;
import com.example.order.domain.OrderItem;
import com.example.order.domain.OrderItemStatus;
import com.example.order.domain.OrderStatus;
import com.example.order.dto.OrderItemRequest;
import com.example.order.dto.ReserveItemMessage;
import com.example.order.repository.OrderRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final RabbitTemplate rabbitTemplate;

    public OrderService(OrderRepository orderRepository, RabbitTemplate rabbitTemplate) {
        this.orderRepository = orderRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Transactional
    public Order createOrder(List<OrderItemRequest> itemRequests) {
        UUID orderId = UUID.randomUUID();
        Order order = new Order(orderId, OrderStatus.PENDING);
        
        List<OrderItem> items = new ArrayList<>();
        for (OrderItemRequest req : itemRequests) {
            OrderItem item = new OrderItem(
                UUID.randomUUID(),
                order,
                req.getCakeType().toUpperCase(),
                req.getQuantity(),
                OrderItemStatus.PENDING
            );
            items.add(item);
        }
        order.setItems(items);
        
        Order savedOrder = orderRepository.save(order);

        // Send a message per item as requested
        for (OrderItem item : savedOrder.getItems()) {
            ReserveItemMessage message = new ReserveItemMessage(
                orderId,
                item.getId(),
                item.getCakeType(),
                item.getQuantity()
            );
            
            System.out.println("SAGA LOG: Emitting reserve request for Item ID " + item.getId() + " - " + item.getCakeType() + " x" + item.getQuantity());
            rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE_NAME,
                "order.item.reserve",
                message
            );
        }
        
        return savedOrder;
    }

    public Order getOrder(UUID id) {
        return orderRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Order not found"));
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }
}
