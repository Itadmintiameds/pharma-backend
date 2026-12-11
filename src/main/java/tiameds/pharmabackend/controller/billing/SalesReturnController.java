package tiameds.pharmabackend.controller.billing;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tiameds.pharmabackend.dto.billing.SalesReturnDto;
import tiameds.pharmabackend.enums.CustomerType;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.billing.SalesReturnService;

import java.time.LocalDate;

@RestController
@RequestMapping("/sales-return")
@RequiredArgsConstructor
public class SalesReturnController {

    private final SalesReturnService salesReturnService;

    // Reads billingId, optional salesReturnDate, the total amounts, and per
    // line productId / batchId / salesReturnQuantity / salesReturnReason /
    // amounts. Amounts are computed on the client and stored as sent.
    @PreAuthorize("@access.has('SALES_RETURN/SALES_RETURN/CREATE')")
    @PostMapping("/create")
    public ResponseEntity<?> createSalesReturn(
            @RequestBody SalesReturnDto salesReturnDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        SalesReturnDto response = salesReturnService.createSalesReturn(
                salesReturnDto,
                currentUser.getUser());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    // One page of the pharmacy's sales returns, newest first. page is
    // zero-based; size defaults to 20, max 100. search ignores case, spaces
    // and punctuation. fromDate / toDate (yyyy-MM-dd, both inclusive) narrow
    // by return date; customerType (WALK_IN, OP_PATIENT, ...) by the bill's
    // customer type.
    @PreAuthorize("@access.has('SALES_RETURN/SALES_RETURN/VIEW')")
    @GetMapping("/allSalesReturn")
    public ResponseEntity<?> getAllSalesReturns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) CustomerType customerType,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(salesReturnService.getAllSalesReturns(
                currentUser.getUser(), page, size, search, fromDate, toDate, customerType));
    }


    // KPI cards for the sales return screen: number of returns and total
    // amount refunded, for the selected pharmacy.
    @PreAuthorize("@access.has('SALES_RETURN/SALES_RETURN/VIEW')")
    @GetMapping("/kpi")
    public ResponseEntity<?> getSalesReturnKpis(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(salesReturnService.getSalesReturnKpis(currentUser.getUser()));
    }


    @PreAuthorize("@access.has('SALES_RETURN/SALES_RETURN/VIEW')")
    @GetMapping("/{salesReturnId}")
    public ResponseEntity<?> getSalesReturnById(
            @PathVariable Long salesReturnId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        SalesReturnDto salesReturn = salesReturnService.getSalesReturnById(
                salesReturnId,
                currentUser.getUser());

        return ResponseEntity.ok(salesReturn);
    }
}
