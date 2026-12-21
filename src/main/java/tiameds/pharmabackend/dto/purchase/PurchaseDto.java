package tiameds.pharmabackend.dto.purchase;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import tiameds.pharmabackend.enums.ReturnStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class PurchaseDto {

    private Long purchaseId;
    private String pharmacyId;
    private String warehouseId;
    // Optional on create. destinationPharmacyId is derived from the indent on the
    // server; any value sent for it is ignored.
    private Long stockIndentId;
    private String destinationPharmacyId;
    private Long supplierId;
    private String supplierName;
    private String grnNo;
    private String invoiceNo;
    private LocalDateTime invoiceDate;
    private BigDecimal invoiceAmount;
    private String paymentType;
    private Long creditDays;
    private String supplierPaymentStatus;
    private BigDecimal totalGrossAmount;
    private BigDecimal totalDiscount;
    private BigDecimal totalGst;
    private BigDecimal totalNetAmount;

    // Server-controlled: ignored on create, always reported on read.
    private ReturnStatus returnStatus;

    // Read-only, computed on every GET from live supplier payments and
    // confirmed purchase returns (not stored; ignored on create).
    // Credit purchase: outstanding = totalNetAmount - paid - returned, floored
    // at 0; the excess below 0 is supplierCreditAmount. Other purchases were
    // paid upfront: outstanding 0, returns are supplier credit.
    private BigDecimal paidAmount;
    private BigDecimal returnedAmount;
    private BigDecimal outstandingAmount;
    private BigDecimal supplierCreditAmount;

    private String createdBy;
    private LocalDateTime createdAt;
    private String modifiedBy;
    private LocalDateTime modifiedAt;
    private List<PurchaseDetailsDto> purchaseDetails;

    // Read-only. Set by GET /purchase/page only (left out of every other
    // response): per product + batch, what the returns raised against this
    // purchase have already sent back. Every return counts except a deleted
    // draft, current line revisions only, as the purchase return picker counts.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<PurchaseReturnedLineDto> returnedLines;
}
