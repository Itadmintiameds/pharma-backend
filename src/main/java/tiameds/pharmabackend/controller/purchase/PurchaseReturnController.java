package tiameds.pharmabackend.controller.purchase;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.purchase.PurchaseReturnCancelRequest;
import tiameds.pharmabackend.dto.purchase.PurchaseReturnDto;
import tiameds.pharmabackend.dto.purchase.PurchaseReturnListFilter;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.purchase.PurchaseReturnService;

import java.util.List;

@RestController
@RequestMapping("/purchase-return")
@RequiredArgsConstructor
public class PurchaseReturnController {

    private final PurchaseReturnService purchaseReturnService;

    @PreAuthorize("@access.has('PURCHASE_RETURN/PURCHASE_RETURN/CREATE')")
    @PostMapping("/create")
    public ResponseEntity<?> createPurchaseReturn(
            @RequestBody PurchaseReturnDto purchaseReturnDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PurchaseReturnDto response = purchaseReturnService.createPurchaseReturn(
                purchaseReturnDto,
                currentUser.getUser());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    @PreAuthorize("@access.has('PURCHASE_RETURN/PURCHASE_RETURN/VIEW')")
    @GetMapping("/allPurchaseReturn")
    public ResponseEntity<?> getAllPurchaseReturns(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<PurchaseReturnDto> purchaseReturns =
                purchaseReturnService.getAllPurchaseReturns(currentUser.getUser());

        return ResponseEntity.ok(purchaseReturns);
    }


    // One page of the purchase return list screen, newest first. page is
    // zero-based; size is capped at PageResponse.MAX_SIZE. Filters (all
    // optional) are bound into PurchaseReturnListFilter: search (return no.,
    // invoice no., supplier name), supplierId, state (supplier state), status
    // (Draft / Confirmed / Cancelled), fromDate / toDate (yyyy-MM-dd on the
    // return date, both days included). /allPurchaseReturn is unchanged: the
    // add / edit / view return screens still need every return to work out
    // what is already returned on a purchase.
    @PreAuthorize("@access.has('PURCHASE_RETURN/PURCHASE_RETURN/VIEW')")
    @GetMapping("/page")
    public ResponseEntity<?> getPurchaseReturnPage(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @ModelAttribute PurchaseReturnListFilter filter) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PageResponse<PurchaseReturnDto> purchaseReturns =
                purchaseReturnService.getPurchaseReturnPage(currentUser.getUser(), page, size, filter);

        return ResponseEntity.ok(purchaseReturns);
    }


    // Edits a draft return. Sending status CONFIRMED here is what takes the
    // stock out — a draft moves no inventory until this call. Sending
    // isDraftDeleted: true deletes the draft (it is flagged, not removed) and
    // ignores the rest of the body.
    @PreAuthorize("@access.has('PURCHASE_RETURN/PURCHASE_RETURN/EDIT')")
    @PutMapping("/{purchaseReturnId}")
    public ResponseEntity<?> updatePurchaseReturn(
            @PathVariable Long purchaseReturnId,
            @RequestBody PurchaseReturnDto purchaseReturnDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PurchaseReturnDto response = purchaseReturnService.updatePurchaseReturn(
                purchaseReturnId,
                purchaseReturnDto,
                currentUser.getUser());

        return ResponseEntity.ok(response);
    }


    // Revises lines on a draft or confirmed return. Only editReason, the three
    // totals and, per line, purchaseReturnDetailId / purchaseReturnQuantity /
    // freeReturnQuantity / grossAmount / gstAmount / netAmount are read from
    // the body.
    @PreAuthorize("@access.has('PURCHASE_RETURN/PURCHASE_RETURN/EDIT')")
    @PutMapping("/{purchaseReturnId}/edit")
    public ResponseEntity<?> editPurchaseReturn(
            @PathVariable Long purchaseReturnId,
            @RequestBody PurchaseReturnDto purchaseReturnDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PurchaseReturnDto response = purchaseReturnService.editPurchaseReturn(
                purchaseReturnId,
                purchaseReturnDto,
                currentUser.getUser());

        return ResponseEntity.ok(response);
    }


    // Cancels a confirmed return: its stock goes back into inventory and it stops
    // counting against the supplier's payable. Body: { "cancelReason": "..." }.
    @PreAuthorize("@access.has('PURCHASE_RETURN/PURCHASE_RETURN/EDIT')")
    @PutMapping("/{purchaseReturnId}/cancel")
    public ResponseEntity<?> cancelPurchaseReturn(
            @PathVariable Long purchaseReturnId,
            @RequestBody PurchaseReturnCancelRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PurchaseReturnDto response = purchaseReturnService.cancelPurchaseReturn(
                purchaseReturnId,
                request != null ? request.getCancelReason() : null,
                currentUser.getUser());

        return ResponseEntity.ok(response);
    }


    @PreAuthorize("@access.has('PURCHASE_RETURN/PURCHASE_RETURN/VIEW')")
    @GetMapping("/{purchaseReturnId}")
    public ResponseEntity<?> getPurchaseReturnById(
            @PathVariable Long purchaseReturnId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PurchaseReturnDto purchaseReturn =
                purchaseReturnService.getPurchaseReturnById(purchaseReturnId, currentUser.getUser());

        return ResponseEntity.ok(purchaseReturn);
    }
}
