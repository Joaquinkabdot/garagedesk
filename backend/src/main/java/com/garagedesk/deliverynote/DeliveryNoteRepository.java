package com.garagedesk.deliverynote;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryNoteRepository extends JpaRepository<DeliveryNote, Long> {

    @EntityGraph(attributePaths = {"lines", "lines.matchedPart"})
    Optional<DeliveryNote> findWithLinesById(Long id);

    Page<DeliveryNote> findAllBy(Pageable pageable);

    boolean existsBySupplierTaxIdAndNoteNumberAndStatus(String supplierTaxId, String noteNumber,
                                                       DeliveryNoteStatus status);
}
