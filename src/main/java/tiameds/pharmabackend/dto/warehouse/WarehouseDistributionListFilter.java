package tiameds.pharmabackend.dto.warehouse;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

// Query parameters of GET /warehouse/distribution/warehouse/list. Every field
// is optional.
@Data
public class WarehouseDistributionListFilter {

    // Matches allocation (transfer) no. and the source / destination store
    // name, ignoring case, spaces and punctuation.
    private String search;

    // Current status: the constant (DISTRIBUTION_CREATED / PRODUCTS_DISPATCHED /
    // STOCK_RECEIVED / STOCK_REJECTED) or the screen label (Ready to Dispatch /
    // Pending Receipt / Completed / Rejected). "All" or blank = no filter.
    private String status;

    // yyyy-MM-dd bounds on allocationDate, both days included.
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    // Source store id (warehouse or pharmacy), exact, as
    // /warehouse/list/filter-options lists it.
    private String sourceId;

    // Destination store id (warehouse or pharmacy), exact, as
    // /warehouse/list/filter-options lists it.
    private String destinationId;
}
