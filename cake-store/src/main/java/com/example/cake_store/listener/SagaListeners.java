package com.example.cake_store.listener;

import com.example.cake_store.config.RabbitConfig;
import com.example.cake_store.domain.CakeStock;
import com.example.cake_store.dto.CompensateItemMessage;
import com.example.cake_store.dto.ReservationResponseMessage;
import com.example.cake_store.dto.ReserveItemMessage;
import com.example.cake_store.repository.CakeStockRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SagaListeners {

    private final CakeStockRepository cakeStockRepository;
    private final RabbitTemplate rabbitTemplate;

    public SagaListeners(CakeStockRepository cakeStockRepository, RabbitTemplate rabbitTemplate) {
        this.cakeStockRepository = cakeStockRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(queues = RabbitConfig.RESERVE_QUEUE)
    @Transactional
    public synchronized void handleReserveRequest(ReserveItemMessage message) {
        System.out.println("SAGA LOG: Received reserve request for Item ID " + message.getItemId() + 
                           " (" + message.getCakeType() + " x" + message.getQuantity() + ")");

        CakeStock stock = cakeStockRepository.findById(message.getCakeType()).orElse(null);
        boolean success = false;
        String reason = null;

        if (stock == null) {
            reason = "Cake type not offered by store: " + message.getCakeType();
        } else if (stock.getAvailableQuantity() < message.getQuantity()) {
            reason = "Insufficient stock. Available: " + stock.getAvailableQuantity() + ", Requested: " + message.getQuantity();
        } else {
            // Success: decrement stock
            stock.setAvailableQuantity(stock.getAvailableQuantity() - message.getQuantity());
            cakeStockRepository.save(stock);
            success = true;
            System.out.println("SAGA LOG: Reserved stock successfully. Remaining " + message.getCakeType() + ": " + stock.getAvailableQuantity());
        }

        ReservationResponseMessage response = new ReservationResponseMessage(
            message.getOrderId(),
            message.getItemId(),
            message.getCakeType(),
            message.getQuantity(),
            success,
            reason
        );

        rabbitTemplate.convertAndSend(
            RabbitConfig.EXCHANGE_NAME,
            "cake-store.item.reserved",
            response
        );
    }

    @RabbitListener(queues = RabbitConfig.COMPENSATE_QUEUE)
    @Transactional
    public synchronized void handleCompensateRequest(CompensateItemMessage message) {
        System.out.println("SAGA LOG: Received COMPENSATE request for Item ID " + message.getItemId() + 
                           " (" + message.getCakeType() + " x" + message.getQuantity() + ")");

        CakeStock stock = cakeStockRepository.findById(message.getCakeType()).orElse(null);
        if (stock != null) {
            stock.setAvailableQuantity(stock.getAvailableQuantity() + message.getQuantity());
            cakeStockRepository.save(stock);
            System.out.println("SAGA LOG: Compensated stock successfully. Restored " + message.getCakeType() + 
                               " by " + message.getQuantity() + ". New available quantity: " + stock.getAvailableQuantity());
        } else {
            System.err.println("SAGA ERROR: Attempted compensation on non-existent cake type: " + message.getCakeType());
        }
    }
}
