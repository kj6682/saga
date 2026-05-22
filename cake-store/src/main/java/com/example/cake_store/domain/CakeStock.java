package com.example.cake_store.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cake_stock")
public class CakeStock {

    @Id
    private String cakeType;
    private int availableQuantity;

    public CakeStock() {}

    public CakeStock(String cakeType, int availableQuantity) {
        this.cakeType = cakeType;
        this.availableQuantity = availableQuantity;
    }

    public String getCakeType() {
        return cakeType;
    }

    public void setCakeType(String cakeType) {
        this.cakeType = cakeType;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(int availableQuantity) {
        this.availableQuantity = availableQuantity;
    }
}
