package com.garagedesk.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    /** Matches name, phone or any of the customer's plates, which is how reception looks people up. */
    @Query(value = """
            select distinct c from Customer c left join c.vehicles v
            where lower(c.fullName) like lower(concat('%', :q, '%'))
               or c.phone like concat('%', :q, '%')
               or v.plate like upper(concat('%', :plate, '%'))
            """,
            countQuery = """
            select count(distinct c) from Customer c left join c.vehicles v
            where lower(c.fullName) like lower(concat('%', :q, '%'))
               or c.phone like concat('%', :q, '%')
               or v.plate like upper(concat('%', :plate, '%'))
            """)
    Page<Customer> search(@Param("q") String query, @Param("plate") String plate, Pageable pageable);
}
