package tiameds.pharmabackend.dto.warehouse;

import lombok.Data;

import java.time.LocalDate;

/**
 * One line of the purchase that fulfilled a Stock Indent, as the Create
 * Allocation "Products from Purchase Invoice" table shows it.
 *
 * Every quantity is in the base (smallest) unit, the unit allocations and
 * warehouse stock are kept in; divide by {@code unitContains} for purchase units.
 * Requested / allocated / pending are per product across the whole indent, so
 * rows for two batches of one product carry the same three values.
 */
@Data
public class StockIndentInvoiceProductResponse {

    private String productId;
    private String productName;
    private String packagingId;
    private String batchId;
    private String batchNo;
    private LocalDate expiryDate;
    private String purchaseUnit;
    private String smallestUnit;
    private Long unitContains;

    private Long purchasedQty;
    private Long requestedQty;
    private Long allocatedQty;
    private Long pendingQty;
    private Long availableQty;
}
