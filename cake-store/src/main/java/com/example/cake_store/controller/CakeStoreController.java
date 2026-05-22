package com.example.cake_store.controller;

import com.example.cake_store.domain.CakeStock;
import com.example.cake_store.repository.CakeStockRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/cakes")
public class CakeStoreController {

    private final CakeStockRepository cakeStockRepository;

    public CakeStoreController(CakeStockRepository cakeStockRepository) {
        this.cakeStockRepository = cakeStockRepository;
    }

    @GetMapping
    public ResponseEntity<List<CakeStock>> getCakes() {
        return ResponseEntity.ok(cakeStockRepository.findAll());
    }
}
