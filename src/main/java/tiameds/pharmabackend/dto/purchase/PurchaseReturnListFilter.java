package tiameds.pharmabackend.dto.purchase;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

// Query parameters of GET /purchase-return/page. Every field is optional.
@Data
public class PurchaseReturnListFilter {

    // Matches return no., invoice no. and supplier name, ignoring case, spaces
    // and punctuation.
    private String search;

    // Supplier id of the return's purchase, exact.
    private Long supplierId;

    // State of the return's supplier, exact against the trimmed stored value
    // (as /supplier/filter-options lists it). "All" / "All States" / blank = no filter.
    private String state;

    // "Draft", "Confirmed" or "Cancelled" (case-insensitive), or the constant
    // names. "All" / "All Status" / blank = no filter.
    private String status;

    // yyyy-MM-dd bounds on purchaseReturnDate, both days included.
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;
}
