package tiameds.pharmabackend.dto.supplier;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

// Query parameters of GET /supplier-payments/page. Every field is optional.
@Data
public class SupplierPaymentListFilter {

    // Matches payment no., invoice no., GRN no. and supplier name, ignoring
    // case, spaces and punctuation.
    private String search;

    // yyyy-MM-dd bounds on supplierPaymentDate, both days included.
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    // Supplier id, as /supplier-payments/filter-options lists it.
    private Long supplierId;

    // "Cash", "UPI", "Cheque", "Bank Transfer" (case-insensitive);
    // "All" or blank = no filter.
    private String paymentMode;
}
