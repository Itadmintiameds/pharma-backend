package tiameds.pharmabackend.dto.product;

import lombok.Data;

// Query-param filters for GET /product/stock-summary. Every field is optional;
// null (or false) means "no restriction" on it.
@Data
public class ProductStockSummaryFilter {

    // Product / brand name, ignoring case, spaces and punctuation.
    private String search;

    // Category master id.
    private Long categoryId;

    // ACTIVE, NEAR_EXPIRY, EXPIRED, OUT_OF_STOCK (the row's overallStatus), or
    // LOW_STOCK (1..LOW_STOCK_MAX units) / SLOW_MOVING (in stock, at most a few
    // units sold in the last 30 days), which are derived here.
    private String status;

    // Exact manufacturer name, as listed by /stock-summary/filter-options.
    private String manufacturer;

    // "low" (1..LOW_STOCK_MAX units) or "out" (no stock).
    private String stockLevel;

    // Nearest in-stock expiry no later than this many days from today
    // (already expired included).
    private Integer expiryWithinDays;

    // At least one in-stock expired / near-expiry batch.
    private Boolean hasExpired;
    private Boolean hasNearExpiry;

    // True when a filter is set that is computed from stock rather than stored
    // on the product, so it cannot be applied in the database query.
    public boolean needsComputedFilter() {
        return notBlank(status)
                || notBlank(manufacturer)
                || notBlank(stockLevel)
                || expiryWithinDays != null
                || Boolean.TRUE.equals(hasExpired)
                || Boolean.TRUE.equals(hasNearExpiry);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
