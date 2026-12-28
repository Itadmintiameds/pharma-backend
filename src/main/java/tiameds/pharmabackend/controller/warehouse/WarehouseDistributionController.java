package tiameds.pharmabackend.controller.warehouse;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionDispatchRequest;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionListFilter;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionReceiveRequest;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionRequest;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionResponse;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.warehouse.WarehouseDistributionService;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/warehouse/distribution")
@RequiredArgsConstructor
public class WarehouseDistributionController {

    private final WarehouseDistributionService distributionService;

    // Next allocation number to display on a blank create form (preview only)
    @PreAuthorize("@access.has('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/CREATE')")
    @GetMapping("/next-allocation-no")
    public ResponseEntity<?> nextAllocationNo(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(Map.of("allocationNo",
                distributionService.peekNextAllocationNo(currentUser.getUser())));
    }

    // Stock Indent lookup for the Create Allocation form: the indent matching the
    // typed number (within the caller's organization) and its purchase invoice no.
    // pharmacyId optionally narrows it to one pharmacy, since indent numbers
    // used to restart per pharmacy (older indents can still share one).
    @PreAuthorize("@access.has('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/CREATE')")
    @GetMapping("/stock-indent-invoice")
    public ResponseEntity<?> stockIndentInvoice(
            @RequestParam String stockIndentNo,
            @RequestParam(required = false) String pharmacyId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.findStockIndentInvoice(
                stockIndentNo, pharmacyId, currentUser.getUser()));
    }

    // Lines of the purchase linked to a Stock Indent, with the indent's requested /
    // allocated / pending quantity and the batch stock in the source warehouse —
    // the "Products from Purchase Invoice" table on Create Allocation step 4.
    @PreAuthorize("@access.has('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/CREATE')")
    @GetMapping("/stock-indent/{stockIndentId}/invoice-products")
    public ResponseEntity<?> stockIndentInvoiceProducts(
            @PathVariable Long stockIndentId,
            @RequestParam String sourceId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getStockIndentInvoiceProducts(
                stockIndentId, sourceId, currentUser.getUser()));
    }

    // Allocations raised against a Stock Indent, with their lines — the "Allocation
    // Details" card on the Stock Indent view.
    @PreAuthorize("@access.has('STOCK_INDENT/STOCK_INDENT/VIEW')")
    @GetMapping("/stock-indent/{stockIndentId}/allocations")
    public ResponseEntity<?> stockIndentAllocations(
            @PathVariable Long stockIndentId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getByStockIndentId(
                stockIndentId, currentUser.getUser()));
    }

    // Create an allocation (DISTRIBUTION_CREATED)
    @PreAuthorize("@access.has('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/CREATE')")
    @PostMapping("/create")
    public ResponseEntity<?> createAllocation(
            @RequestBody WarehouseDistributionRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        WarehouseDistributionResponse response =
                distributionService.createAllocation(request, currentUser.getUser());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Dispatch: source stock leaves (PRODUCTS_DISPATCHED). The optional body carries
    // the quantities actually shipped (which may be less than issued) and a per-line
    // remark; omit it to dispatch every line at its issued quantity.
    @PreAuthorize("@access.hasAny(" +
            "'WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/CREATE', " +
            "'INTER_STORE_TRANSFER/INTER_STORE_TRANSFER/CREATE')")
    @PostMapping("/{distributionId}/dispatch")
    public ResponseEntity<?> dispatch(
            @PathVariable Long distributionId,
            @RequestBody(required = false) WarehouseDistributionDispatchRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        distributionService.dispatch(distributionId, request, currentUser.getUser());

        return ResponseEntity.ok(distributionService.getById(distributionId));
    }

    // Receive: destination stock arrives (STOCK_RECEIVED). The optional body carries
    // the products/quantities that actually arrived; omit it to receive every line at
    // its issued quantity.
    @PreAuthorize("@access.hasAny('WAREHOUSE_RECEIPT/WAREHOUSE_RECEIPT/CREATE', " +
            "'WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/CREATE')")
    @PostMapping("/{distributionId}/receive")
    public ResponseEntity<?> receive(
            @PathVariable Long distributionId,
            @RequestBody(required = false) WarehouseDistributionReceiveRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        distributionService.receive(distributionId, request, currentUser.getUser());

        return ResponseEntity.ok(distributionService.getById(distributionId));
    }

    // One page of this warehouse's distributions (incoming + outgoing) as summary
    // rows, newest first. page is zero-based; size is capped at
    // PageResponse.MAX_SIZE. Filters (all optional) are bound into
    // WarehouseDistributionListFilter: search (allocation no., source /
    // destination store name), status (constant or screen label; "All" or blank =
    // no filter), fromDate / toDate (yyyy-MM-dd on allocationDate, both days
    // included), sourceId / destinationId (exact store id, as
    // /warehouse/list/filter-options lists them).
    @PreAuthorize("@access.has('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW')")
    @GetMapping("/warehouse/list")
    public ResponseEntity<?> getAll(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @ModelAttribute WarehouseDistributionListFilter filter) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getAll(currentUser.getUser(), page, size, filter));
    }

    // Source / destination store dropdowns for /warehouse/list: every store at
    // either end of this warehouse's transfer list, with its name.
    @PreAuthorize("@access.has('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW')")
    @GetMapping("/warehouse/list/filter-options")
    public ResponseEntity<?> getListFilterOptions(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getListFilterOptions(currentUser.getUser()));
    }

    // One page of distributions shipped FROM this warehouse / pharmacy (it is the
    // source), newest first. page is zero-based; size is capped at
    // PageResponse.MAX_SIZE. search matches allocation no. and the source /
    // destination store name, ignoring case, spaces and punctuation. status is the
    // current status: the constant (DISTRIBUTION_CREATED / PRODUCTS_DISPATCHED /
    // STOCK_RECEIVED / STOCK_REJECTED) or the screen label (Ready to Dispatch /
    // Pending Receipt / Completed / Rejected); "All" or blank = no filter.
    // fromDate / toDate (yyyy-MM-dd) bound allocationDate, both days included.
    @PreAuthorize("@access.has('INTER_STORE_TRANSFER/INTER_STORE_TRANSFER/VIEW')")
    @GetMapping("/warehouse/source")
    public ResponseEntity<?> getBySource(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getBySource(
                currentUser.getUser(), page, size, search, status, fromDate, toDate));
    }

    // One page of distributions shipped TO this warehouse / pharmacy (it is the
    // destination), newest first. Same params as /warehouse/source: page
    // (zero-based), size (capped at PageResponse.MAX_SIZE), search (allocation no.,
    // source / destination store name), status (current status, constant or screen
    // label; "All" or blank = no filter), fromDate / toDate (yyyy-MM-dd, both days
    // included, on allocationDate).
    @PreAuthorize("@access.has('WAREHOUSE_RECEIPT/WAREHOUSE_RECEIPT/VIEW')")
    @GetMapping("/warehouse/destination")
    public ResponseEntity<?> getByDestination(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getByDestination(
                currentUser.getUser(), page, size, search, status, fromDate, toDate));
    }

    // KPI cards for the destination screen: pending receipts (PRODUCTS_DISPATCHED),
    // received today, and products received today — all for this warehouse/pharmacy
    // as the destination.
    @PreAuthorize("@access.has('WAREHOUSE_RECEIPT/WAREHOUSE_RECEIPT/VIEW')")
    @GetMapping("/warehouse/destination/kpi")
    public ResponseEntity<?> getDestinationKpis(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getDestinationKpis(currentUser.getUser()));
    }

    // KPI cards for the source screen: ready to dispatch (DISTRIBUTION_CREATED),
    // pending receipt (PRODUCTS_DISPATCHED) and completed (STOCK_RECEIVED) — all for
    // this warehouse/pharmacy as the source.
    @PreAuthorize("@access.has('INTER_STORE_TRANSFER/INTER_STORE_TRANSFER/VIEW')")
    @GetMapping("/warehouse/source/kpi")
    public ResponseEntity<?> getSourceKpis(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getSourceKpis(currentUser.getUser()));
    }

    // KPI cards for the "my requests" screen, scoped to the acting warehouse as the
    // requesting warehouse: total transfers (all time), completed (STOCK_RECEIVED),
    // pending (PRODUCTS_DISPATCHED) and ready to dispatch (DISTRIBUTION_CREATED).
    @PreAuthorize("@access.has('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW')")
    @GetMapping("/warehouse/requested-by/kpi")
    public ResponseEntity<?> getRequestedByKpis(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getRequestedByKpis(currentUser.getUser()));
    }

    // Read one distribution with its lines and current status
    @PreAuthorize("@access.hasAny('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW', " +
            "'WAREHOUSE_RECEIPT/WAREHOUSE_RECEIPT/VIEW', " +
            "'INTER_STORE_TRANSFER/INTER_STORE_TRANSFER/VIEW')")
    @GetMapping("/{distributionId}")
    public ResponseEntity<WarehouseDistributionResponse> getById(
            @PathVariable Long distributionId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getById(distributionId));
    }

    // Get product details for damaged stock that is not returned
    @PreAuthorize("@access.hasAny('WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW', " +
            "'WAREHOUSE_RECEIPT/WAREHOUSE_RECEIPT/VIEW')")
    @GetMapping("/damaged-not-returned")
    public ResponseEntity<?> getDamagedStockNotReturned(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(distributionService.getDamagedStockNotReturned(currentUser.getUser()));
    }
}
