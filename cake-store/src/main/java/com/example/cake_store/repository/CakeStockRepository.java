package com.example.cake_store.repository;

import com.example.cake_store.domain.CakeStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CakeStockRepository extends JpaRepository<CakeStock, String> {
}
