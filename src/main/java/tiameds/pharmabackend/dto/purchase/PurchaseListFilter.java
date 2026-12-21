package tiameds.pharmabackend.dto.purchase;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

// Query parameters of GET /purchase/page. Every field is optional.
@Data
public class PurchaseListFilter {

    // Supplier name, invoice no., GRN no., payment type, invoice date
    // (dd-mm-yyyy) and the product name / batch number on any line, ignoring
    // case, spaces and punctuation.
    private String search;

    // Supplier id of the purchase, exact.
    private Long supplierId;

    // "Cash" or "Credit", case-insensitive. Credit is a purchase whose payment
    // type is CREDIT; Cash is every other purchase, a blank payment type
    // included (the purchase return picker's rule). "All" / blank = no filter.
    private String paymentType;

    // "Not Returned", "Partially Returned" or "Fully Returned" (or the constant
    // names), case-insensitive. Worked out from the returns raised against the
    // purchase, the same way the purchase return picker shows it; see
    // PurchaseServiceImpl.returnStatusPredicate. "All" / blank = no filter.
    private String returnStatus;

    // yyyy-MM-dd bounds on invoiceDate, both days included. A purchase with no
    // invoice date is kept.
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;
}
