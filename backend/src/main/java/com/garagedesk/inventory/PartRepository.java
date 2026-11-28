package com.garagedesk.inventory;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PartRepository extends JpaRepository<Part, Long> {

    Optional<Part> findBySkuKey(String skuKey);

    Page<Part> findByNameContainingIgnoreCaseOrSkuContainingIgnoreCase(String name, String sku, Pageable pageable);

    @Query("select count(p) from Part p where p.stockQuantity <= p.minStock")
    long countLowStock();
}
