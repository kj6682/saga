package com.example.cake_store.dto;

import java.util.UUID;

public class ReservationResponseMessage {
    private UUID orderId;
    private UUID itemId;
    private String cakeType;
    private int quantity;
    private boolean success;
    private String reason;

    public ReservationResponseMessage() {}

    public ReservationResponseMessage(UUID orderId, UUID itemId, String cakeType, int quantity, boolean success, String reason) {
        this.orderId = orderId;
        this.itemId = itemId;
        this.cakeType = cakeType;
        this.quantity = quantity;
        this.success = success;
        this.reason = reason;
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

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
