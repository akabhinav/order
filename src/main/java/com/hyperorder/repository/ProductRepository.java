package com.hyperorder.repository;

import com.hyperorder.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Product entity with optimistic locking for inventory updates.
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findBySku(String sku);

    @Lock(LockModeType.OPTIMISTIC)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdWithOptimisticLock(@Param("id") UUID id);

    @Lock(LockModeType.OPTIMISTIC)
    @Query("SELECT p FROM Product p WHERE p.id IN :ids")
    List<Product> findByIdInWithOptimisticLock(@Param("ids") List<UUID> ids);

    @Query("SELECT p FROM Product p WHERE p.isActive = true")
    List<Product> findAllActive();

    @Query("SELECT p FROM Product p WHERE p.id IN :ids AND p.isActive = true")
    List<Product> findByIdInAndIsActiveTrue(@Param("ids") List<UUID> ids);

    @Query("SELECT p FROM Product p WHERE p.availableQuantity < :threshold AND p.isActive = true")
    List<Product> findLowStock(@Param("threshold") Integer threshold);
}
