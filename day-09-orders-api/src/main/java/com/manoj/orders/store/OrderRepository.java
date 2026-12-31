package com.manoj.orders.store;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Spring Data writes the queries from the method names. The entity graph adds the lines with a join. */
public interface OrderRepository
        extends JpaRepository<CustomerOrder, Long>, JpaSpecificationExecutor<CustomerOrder> {

    @EntityGraph(attributePaths = "lines.product")
    Optional<CustomerOrder> findWithLinesById(long id);

    @EntityGraph(attributePaths = "lines.product")
    Optional<CustomerOrder> findWithLinesByReference(String reference);
}
