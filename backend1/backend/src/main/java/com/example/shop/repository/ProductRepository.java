package com.example.shop.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.shop.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Query("select p from Product p where p.id = ?1 and p.active = true and (p.store.approved is null or p.store.approved = true)")
    Optional<Product> findByIdAndActiveTrue(Long id);

    Page<Product> findByStoreIdAndActiveTrueAndTitleContainingIgnoreCase(Long storeId, String q, Pageable pageable);
    @Query("select p from Product p where p.active = true and lower(p.title) like lower(concat('%', ?1, '%')) and (p.store.approved is null or p.store.approved = true)")
    Page<Product> findByActiveTrueAndTitleContainingIgnoreCase(String q, Pageable pageable);

    /** Atomic: stock kam ho to 0 rows update hoti hain, isse overselling nahi hoti. */
    @Modifying(flushAutomatically = true)
    @Query("update Product p set p.stock = p.stock - :qty where p.id = :id and p.stock >= :qty")
    int decrementStock(@Param("id") Long id, @Param("qty") int qty);

    @Modifying(flushAutomatically = true)
    @Query("update Product p set p.stock = p.stock + :qty where p.id = :id")
    int incrementStock(@Param("id") Long id, @Param("qty") int qty);
}
