package tiameds.pharmabackend.dto.auditReports;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

// One location + product + batch row of the Stock Details table.
// closingStock = damagedStock + expiredStock + availableStock.
@Data
@JsonPropertyOrder({
        "locationType", "locationName", "productName", "batchNo", "expiryDate",
        "purchasePrice", "mrp",
        "closingStock", "damagedStock", "expiredStock", "availableStock",
        "costPrice", "sellingPrice"})
public class CurrentStockSummaryRowDto {

    // PHARMACY or WAREHOUSE.
    private String locationType;
    private String locationName;

    private String productName;
    private String batchNo;

    @JsonFormat(pattern = "dd-MMM-yyyy", locale = "en")
    private LocalDate expiryDate;

    // Per-unit prices of the batch (the stock columns are in units).
    private BigDecimal purchasePrice;
    private BigDecimal mrp;

    private Long closingStock;
    private Long damagedStock;
    private Long expiredStock;
    private Long availableStock;

    // costPrice    = purchasePrice (per unit) * availableStock
    // sellingPrice = mrp (per unit)           * availableStock
    private BigDecimal costPrice;
    private BigDecimal sellingPrice;
}
