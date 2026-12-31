package com.manoj.orders.store;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, String> {

    /**
     * Reads the products and keeps other orders away from them until the transaction ends. They are
     * locked in sku order, so two orders can never each hold a product the other one is waiting for.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.sku in :skus order by p.sku")
    List<Product> lock(Collection<String> skus);

    /** The database does the adding, so it does not matter how old our copy of the product is. */
    @Modifying
    @Query("update Product p set p.stock = p.stock + :quantity where p.sku = :sku")
    void putBack(String sku, int quantity);
}
