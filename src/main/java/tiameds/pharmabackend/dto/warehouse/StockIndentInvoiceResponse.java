package tiameds.pharmabackend.dto.warehouse;

import lombok.Data;

/**
 * Result of looking up a Stock Indent by its number on the Create Allocation
 * form: the indent itself plus the invoice number of the purchase that
 * fulfilled it. {@code purchaseInvoiceNo} is null when no purchase has been
 * linked to the indent yet.
 */
@Data
public class StockIndentInvoiceResponse {

    private Long stockIndentId;
    private String stockIndentNo;
    private String fromPharmacyId;
    private String fromPharmacyName;
    private String purchaseInvoiceNo;
}
