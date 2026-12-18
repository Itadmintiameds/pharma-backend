package tiameds.pharmabackend.dto.supplier;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// One row of GET /supplier-payments/page: the payment as SupplierPaymentDto
// gives it, plus what the list and its View screen show about the purchase it
// was made against, so the client no longer has to load every purchase.
@Data
@EqualsAndHashCode(callSuper = true)
public class SupplierPaymentListItemDto extends SupplierPaymentDto {

    private String supplierName;
    private String invoiceNo;
    private String grnNo;
    private LocalDateTime invoiceDate;
    private String paymentType;
    private Long creditDays;

    // The purchase's net amount, as the payment screens show it.
    private BigDecimal invoiceAmount;

    // Paid on the same purchase by earlier payments (lower id), so View can
    // show the invoice as it stood just before this payment.
    private Double totalPaidBefore;
}
