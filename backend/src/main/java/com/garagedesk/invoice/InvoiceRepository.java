package com.garagedesk.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    boolean existsByAppointmentId(Long appointmentId);

    @EntityGraph(attributePaths = "customer")
    Page<Invoice> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "lines"})
    Optional<Invoice> findWithLinesById(Long id);

    @Query("select coalesce(sum(i.total), 0) from Invoice i where i.issuedOn between :from and :to")
    BigDecimal revenueBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
