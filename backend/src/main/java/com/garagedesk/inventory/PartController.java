package com.garagedesk.inventory;

import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.NotFoundException;
import com.garagedesk.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Parts catalogue. Simple enough that a separate service layer would only forward calls. */
@Tag(name = "Inventory")
@RestController
@RequestMapping("/api/parts")
@Transactional
public class PartController {

    private final PartRepository parts;

    public PartController(PartRepository parts) {
        this.parts = parts;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PageResponse<PartView> list(@RequestParam(defaultValue = "") String q,
                                       @PageableDefault(size = 50, sort = "name", direction = Sort.Direction.ASC)
                                       Pageable pageable) {
        return PageResponse.of(parts.findByNameContainingIgnoreCaseOrSkuContainingIgnoreCase(q, q, pageable),
                PartView::of);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public PartView get(@PathVariable long id) {
        return PartView.of(find(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PartView create(@Valid @RequestBody PartRequest request) {
        if (parts.findBySkuKey(Part.normalizeSku(request.sku())).isPresent()) {
            throw new BusinessRuleException("duplicate-sku", "SKU " + request.sku() + " already exists");
        }
        return PartView.of(parts.save(new Part(request.sku(), request.name(), request.unitCost(),
                request.salePrice(), request.minStock())));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
    @PutMapping("/{id}")
    public PartView update(@PathVariable long id, @Valid @RequestBody PartRequest request) {
        Part part = find(id);
        part.update(request.name(), request.unitCost(), request.salePrice(), request.minStock());
        return PartView.of(part);
    }

    private Part find(long id) {
        return parts.findById(id).orElseThrow(() -> new NotFoundException("Part", id));
    }

    public record PartRequest(
            @NotBlank @Size(max = 40) String sku,
            @NotBlank @Size(max = 160) String name,
            @NotNull @DecimalMin("0.00") BigDecimal unitCost,
            @NotNull @DecimalMin("0.00") BigDecimal salePrice,
            @NotNull @DecimalMin("0.00") BigDecimal minStock) {
    }

    public record PartView(Long id, String sku, String name, BigDecimal stockQuantity, BigDecimal minStock,
                           BigDecimal unitCost, BigDecimal salePrice, boolean lowStock) {

        public static PartView of(Part p) {
            return new PartView(p.getId(), p.getSku(), p.getName(), p.getStockQuantity(), p.getMinStock(),
                    p.getUnitCost(), p.getSalePrice(), p.isLowStock());
        }
    }
}
