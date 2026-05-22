package com.example.cake_store.dto;

import java.util.UUID;

public class CompensateItemMessage {
    private UUID orderId;
    private UUID itemId;
    private String cakeType;
    private int quantity;

    public CompensateItemMessage() {}

    public CompensateItemMessage(UUID orderId, UUID itemId, String cakeType, int quantity) {
        this.orderId = orderId;
        this.itemId = itemId;
        this.cakeType = cakeType;
        this.quantity = quantity;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public UUID getItemId() {
        return itemId;
    }

    public void setItemId(UUID itemId) {
        this.itemId = itemId;
    }

    public String getCakeType() {
        return cakeType;
    }

    public void setCakeType(String cakeType) {
        this.cakeType = cakeType;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }
}
