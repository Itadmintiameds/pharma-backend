package tiameds.pharmabackend.service.purchase;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.purchase.PurchaseReturnDto;
import tiameds.pharmabackend.dto.purchase.PurchaseReturnListFilter;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface PurchaseReturnService {

    PurchaseReturnDto createPurchaseReturn(PurchaseReturnDto purchaseReturnDto, UserDetails user);

    List<PurchaseReturnDto> getAllPurchaseReturns(UserDetails user);

    // One page of the purchase return list screen, newest first, with the
    // screen's filters applied in the database. Same scope, row shape and
    // outstanding figures as getAllPurchaseReturns; deleted drafts are left out.
    PageResponse<PurchaseReturnDto> getPurchaseReturnPage(
            UserDetails user, int page, int size, PurchaseReturnListFilter filter);

    PurchaseReturnDto getPurchaseReturnById(Long purchaseReturnId, UserDetails user);

    // Edits a draft return. Confirming it here is what releases the stock.
    PurchaseReturnDto updatePurchaseReturn(
            Long purchaseReturnId,
            PurchaseReturnDto purchaseReturnDto,
            UserDetails user);

    // Revises the quantity / free quantity of existing lines. Each changed line
    // gets a new revision row; on the header only the edit reason changes.
    PurchaseReturnDto editPurchaseReturn(
            Long purchaseReturnId,
            PurchaseReturnDto purchaseReturnDto,
            UserDetails user);

    // Cancels a confirmed return: puts its stock back and sets it CANCELLED.
    PurchaseReturnDto cancelPurchaseReturn(
            Long purchaseReturnId,
            String cancelReason,
            UserDetails user);

}
