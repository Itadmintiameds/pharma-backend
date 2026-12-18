package tiameds.pharmabackend.controller.supplier;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentDto;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentListFilter;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentListItemDto;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.supplier.SupplierPaymentService;

import java.util.List;

@RestController
@RequestMapping("/supplier-payments")
@RequiredArgsConstructor
public class SupplierPaymentController {

    private final SupplierPaymentService supplierPaymentService;

    // Records a payment against a purchase of the caller's current warehouse or
    // pharmacy and marks that purchase as PAID.
    @PreAuthorize("@access.has('SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/CREATE')")
    @PostMapping("/create")
    public ResponseEntity<?> createPayment(
            @RequestBody SupplierPaymentDto paymentDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        SupplierPaymentDto response = supplierPaymentService.createPayment(
                paymentDto,
                currentUser.getUser());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    @PreAuthorize("@access.has('SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW')")
    @GetMapping("/allSupplierPayments")
    public ResponseEntity<?> getAllPayments(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<SupplierPaymentDto> payments =
                supplierPaymentService.getAllPayments(currentUser.getUser());

        return ResponseEntity.ok(payments);
    }


    // One page of the supplier payment list for the current pharmacy / warehouse,
    // newest first. page is zero-based; size is capped at PageResponse.MAX_SIZE.
    // search matches payment no., invoice no., GRN no. and supplier name;
    // fromDate / toDate (yyyy-MM-dd) bound the payment date, both days included;
    // supplierId is exact; paymentMode is case-insensitive ("All" or blank = no
    // filter). Each row carries its purchase's supplier name, invoice no., GRN
    // no., invoice date / amount, payment type, credit days and the amount paid
    // on that purchase before it. /allSupplierPayments stays for other callers.
    @PreAuthorize("@access.has('SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW')")
    @GetMapping("/page")
    public ResponseEntity<?> getPaymentPage(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @ModelAttribute SupplierPaymentListFilter filter) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PageResponse<SupplierPaymentListItemDto> payments =
                supplierPaymentService.getPaymentPage(currentUser.getUser(), page, size, filter);

        return ResponseEntity.ok(payments);
    }


    // Suppliers with at least one payment at the current location, for the
    // supplier payment list's supplier filter.
    @PreAuthorize("@access.has('SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW')")
    @GetMapping("/filter-options")
    public ResponseEntity<?> getPaymentFilterOptions(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(supplierPaymentService.getPaymentFilterOptions(currentUser.getUser()));
    }


    // KPI cards for the supplier payment list: total supplier payable, overdue
    // payable and supplier credit, for the current warehouse or pharmacy.
    @PreAuthorize("@access.has('SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW')")
    @GetMapping("/kpi")
    public ResponseEntity<?> getSupplierPaymentKpis(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(supplierPaymentService.getSupplierPaymentKpis(currentUser.getUser()));
    }


    @PreAuthorize("@access.has('SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW')")
    @GetMapping("/purchase/{purchaseId}")
    public ResponseEntity<?> getPaymentsByPurchase(
            @PathVariable Long purchaseId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<SupplierPaymentDto> payments = supplierPaymentService.getPaymentsByPurchase(
                purchaseId,
                currentUser.getUser());

        return ResponseEntity.ok(payments);
    }


    @PreAuthorize("@access.has('SUPPLIER_PAYMENT/SUPPLIER_PAYMENT/VIEW')")
    @GetMapping("/getById/{supplierPaymentId}")
    public ResponseEntity<?> getPaymentById(
            @PathVariable Long supplierPaymentId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        SupplierPaymentDto payment = supplierPaymentService.getPaymentById(
                supplierPaymentId,
                currentUser.getUser());

        return ResponseEntity.ok(payment);
    }
}
