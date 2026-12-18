package tiameds.pharmabackend.controller.purchase;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tiameds.pharmabackend.dto.purchase.PurchaseDto;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.purchase.PurchaseService;

import java.util.List;

@RestController
@RequestMapping("/purchase")
@RequiredArgsConstructor
public class PurchaseController {

    private final PurchaseService purchaseService;

    @PreAuthorize("@access.has('PURCHASE/PURCHASE/CREATE')")
    @PostMapping("/create")
    public ResponseEntity<?> createPurchase(
            @RequestBody PurchaseDto purchaseDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PurchaseDto response = purchaseService.createPurchase(
                purchaseDto,
                currentUser.getUser());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    // Uniqueness check for supplier + invoice number + invoice year, called by the
    // frontend before a purchase is submitted.
    @PreAuthorize("@access.has('PURCHASE/PURCHASE/CREATE')")
    @GetMapping("/check-invoice")
    public ResponseEntity<?> checkInvoiceExists(
            @RequestParam Long supplierId,
            @RequestParam String invoiceNo,
            @RequestParam Integer year,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        boolean exists = purchaseService.checkInvoiceExists(
                supplierId,
                invoiceNo,
                year,
                currentUser.getUser());

        return ResponseEntity.ok(exists);
    }


    // Stock Indents already linked to a purchase — the Goods Receipt "Stock
    // Indent ID" dropdown hides these, since an indent fits only one purchase.
    @PreAuthorize("@access.has('PURCHASE/PURCHASE/CREATE')")
    @GetMapping("/linked-stock-indents")
    public ResponseEntity<?> getLinkedStockIndentIds(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(
                purchaseService.getLinkedStockIndentIds(currentUser.getUser()));
    }


    @PreAuthorize("@access.has('PURCHASE/PURCHASE/VIEW')")
    @GetMapping("/allPurchase")
    public ResponseEntity<?> getAllPurchases(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<PurchaseDto> purchases =
                purchaseService.getAllPurchases(currentUser.getUser());

        return ResponseEntity.ok(purchases);
    }


    @PreAuthorize("@access.has('PURCHASE/PURCHASE/VIEW')")
    @GetMapping("/{purchaseId}")
    public ResponseEntity<?> getPurchaseById(
            @PathVariable Long purchaseId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PurchaseDto purchase =
                purchaseService.getPurchaseById(purchaseId, currentUser.getUser());

        return ResponseEntity.ok(purchase);
    }
}