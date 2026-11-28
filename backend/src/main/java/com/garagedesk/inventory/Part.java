package com.garagedesk.inventory;

import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.util.Locale;

@Entity
@Table(name = "part")
public class Part {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String sku;

    @Column(name = "sku_key", nullable = false, unique = true)
    private String skuKey;

    @Column(nullable = false)
    private String name;

    @Column(name = "stock_quantity", nullable = false)
    private BigDecimal stockQuantity = BigDecimal.ZERO;

    @Column(name = "min_stock", nullable = false)
    private BigDecimal minStock = BigDecimal.ZERO;

    @Column(name = "unit_cost", nullable = false)
    private BigDecimal unitCost;

    @Column(name = "sale_price", nullable = false)
    private BigDecimal salePrice;

    @Version
    private long version;

    protected Part() {
    }

    public Part(String sku, String name, BigDecimal unitCost, BigDecimal salePrice, BigDecimal minStock) {
        this.sku = sku.strip().toUpperCase(Locale.ROOT);
        this.skuKey = normalizeSku(sku);
        update(name, unitCost, salePrice, minStock);
    }

    public void update(String name, BigDecimal unitCost, BigDecimal salePrice, BigDecimal minStock) {
        this.name = name.trim();
        this.unitCost = Money.of(unitCost);
        this.salePrice = Money.of(salePrice);
        this.minStock = minStock;
    }

    /** Stock received from a supplier; the latest purchase price becomes the reference cost. */
    public void receive(BigDecimal quantity, BigDecimal purchasePrice) {
        this.stockQuantity = stockQuantity.add(quantity);
        this.unitCost = Money.of(purchasePrice);
    }

    public void consume(BigDecimal quantity) {
        if (stockQuantity.compareTo(quantity) < 0) {
            throw new BusinessRuleException("insufficient-stock",
                    "Only " + stockQuantity.stripTrailingZeros().toPlainString() + " of " + sku + " in stock");
        }
        this.stockQuantity = stockQuantity.subtract(quantity);
    }

    public boolean isLowStock() {
        return stockQuantity.compareTo(minStock) <= 0;
    }

    /** SKUs are compared ignoring case, spaces, dots and dashes: "W 712/75" == "w712/75". */
    public static String normalizeSku(String sku) {
        return sku.replaceAll("[\\s.\\-]", "").toUpperCase(Locale.ROOT);
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getSkuKey() {
        return skuKey;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getStockQuantity() {
        return stockQuantity;
    }

    public BigDecimal getMinStock() {
        return minStock;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public BigDecimal getSalePrice() {
        return salePrice;
    }
}
