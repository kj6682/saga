package com.example.order.dto;

public class OrderItemRequest {
    private String cakeType;
    private int quantity;

    public OrderItemRequest() {}

    public OrderItemRequest(String cakeType, int quantity) {
        this.cakeType = cakeType;
        this.quantity = quantity;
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
