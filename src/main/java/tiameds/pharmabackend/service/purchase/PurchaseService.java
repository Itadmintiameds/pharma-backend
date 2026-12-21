package tiameds.pharmabackend.service.purchase;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.purchase.PurchaseDto;
import tiameds.pharmabackend.dto.purchase.PurchaseListFilter;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface PurchaseService {

    PurchaseDto createPurchase(PurchaseDto purchaseDto, UserDetails user);

    List<PurchaseDto> getAllPurchases(UserDetails user);

    // One page of purchases, newest first, with the filters applied in the
    // database: the Goods Receipt list screen and the purchase return picker.
    // Same scope, row shape, available stock and outstanding figures as
    // getAllPurchases, plus returnedLines on every row.
    PageResponse<PurchaseDto> getPurchasePage(
            UserDetails user, int page, int size, PurchaseListFilter filter);

    PurchaseDto getPurchaseById(Long purchaseId, UserDetails user);

    // true when this supplier already has that invoice number in that year
    boolean checkInvoiceExists(
            Long supplierId,
            String invoiceNo,
            Integer year,
            UserDetails user);

    // Ids of Stock Indents already linked to a purchase (one indent → one purchase).
    List<Long> getLinkedStockIndentIds(UserDetails user);

}
