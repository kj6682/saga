package com.example.cake_store.config;

import com.example.cake_store.domain.CakeStock;
import com.example.cake_store.repository.CakeStockRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    public CommandLineRunner initDatabase(CakeStockRepository repository) {
        return args -> {
            repository.save(new CakeStock("CHOCOLATE", 5));
            repository.save(new CakeStock("STRAWBERRY", 3));
            repository.save(new CakeStock("VANILLA", 0));
            System.out.println("DATABASE INITIALIZED: Prepopulated Cake Store with CHOCOLATE (5), STRAWBERRY (3), VANILLA (0).");
        };
    }
}
