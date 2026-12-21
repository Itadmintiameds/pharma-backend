package tiameds.pharmabackend.controller.product;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.product.*;
import tiameds.pharmabackend.dto.product.bulk.BulkUploadResponse;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.security.OperatorPasscode;
import tiameds.pharmabackend.service.product.ProductService;
import tiameds.pharmabackend.service.product.bulk.ProductBulkUploadService;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/product")
public class ProductController {

    @Autowired
    private ProductService pharmaProductService;

    @Autowired
    private ProductBulkUploadService bulkUploadService;

    // Imports a CSV of products, packages, batches and opening stock into one
    // pharmacy or one warehouse.
    //
    // Destination: the pharmacyId or warehouseId query param, one of which is required.
    // The X-Pharmacy-Id / X-Warehouse-Id headers are not used.
    //
    // Auth: called by another service, so it is authenticated by the hardcoded
    // passcode in the X-Upload-Passcode header only. The JWT is never read here (see
    // OperatorPasscode.PATHS), even if an access_token cookie comes along.
    //
    // Rows are grouped by "Product Code": all the lines sharing one code become one
    // product, each line becoming a batch under the package its unit/pack-size
    // describes. The import is per-product transactional. Products and batches are
    // shared across the organization, stock is per location: a batch already on record
    // is reused and this location's stock for it is set to the file's figure (added if
    // the location has none, corrected up or down if it does). Re-uploading the same
    // file changes nothing; a corrected file changes only what differs.
    //
    // Pass dryRun=true to validate a file without writing anything (file checks only).
    // Always returns 200: outcomes are reported per row, not as an HTTP error.
    @PostMapping(value = "/bulk-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> bulkUploadProducts(
            @RequestHeader(value = OperatorPasscode.HEADER, required = false) String passcode,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "dryRun", defaultValue = "false") boolean dryRun,
            @RequestParam(value = "pharmacyId", required = false) String pharmacyId,
            @RequestParam(value = "warehouseId", required = false) String warehouseId) {

        if (!OperatorPasscode.isValid(passcode)) {
            Map<String, Object> error = new HashMap<>();
            error.put("message", "Invalid or missing " + OperatorPasscode.HEADER);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
        }

        BulkUploadResponse result = bulkUploadService.upload(file, dryRun, pharmacyId, warehouseId);

        Map<String, Object> response = new HashMap<>();
        response.put("message", summarize(result));
        response.put("count", result.getTotalRows());
        response.put("data", result);
        return ResponseEntity.ok(response);
    }

    // The empty CSV template — the exact header row /product/bulk-upload expects.
    @GetMapping("/bulk-upload/template")
    public ResponseEntity<byte[]> bulkUploadTemplate() {
        byte[] body = bulkUploadService.templateCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"product-bulk-upload-template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(body);
    }

    private String summarize(BulkUploadResponse result) {
        if (!result.getFileErrors().isEmpty()) {
            return "File rejected: " + String.join("; ", result.getFileErrors());
        }
        if (result.isDryRun()) {
            return "Dry run: " + result.getTotalRows() + " row(s) checked, "
                    + result.getRowsFailed() + " would fail. Nothing was saved.";
        }
        return result.getProductsCreated() + " product(s) created, "
                + result.getProductsUpdated() + " updated, "
                + result.getBatchesCreated() + " batch(es) added, "
                + result.getBatchesStockUpdated() + " existing batch(es) stock set, "
                + result.getRowsSkipped() + " row(s) skipped, "
                + result.getRowsFailed() + " row(s) failed";
    }

    @PostMapping("/onboard")
    public ResponseEntity<Map<String, Object>> onboardProduct(@RequestBody ProductDetailsDto dto) {
        ProductDetailsDto savedDto = pharmaProductService.onboardProduct(dto);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product successfully onboarded with ID: " + savedDto.getProductId());
        response.put("data", savedDto);

        return ResponseEntity.ok(response);
    }

    // Partial update of an existing product. Everything in the body is optional —
    // omitted fields and omitted lists are left as they are. Scoped by the same
    // X-Pharmacy-Id / X-Warehouse-Id header as onboarding.
    @PutMapping("/{productId}")
    public ResponseEntity<Map<String, Object>> updateProduct(
            @PathVariable String productId,
            @RequestBody ProductDetailsDto dto) {
        ProductDetailsDto updated = pharmaProductService.updateProduct(productId, dto);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product successfully updated with ID: " + updated.getProductId());
        response.put("data", updated);

        return ResponseEntity.ok(response);
    }

    // Same partial update as PUT /{productId}, but gated by the PRODUCTS/EDIT permission.
    // PUT /{productId} stays open to any authenticated user because the purchase flow
    // edits a freshly created product through it; this one is for editing products later.
    @PutMapping("/{productId}/edit")
    @PreAuthorize("@access.has('PRODUCTS/PRODUCTS/EDIT')")
    public ResponseEntity<Map<String, Object>> editProduct(
            @PathVariable String productId,
            @RequestBody ProductDetailsDto dto) {
        ProductDetailsDto updated = pharmaProductService.updateProduct(productId, dto);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product successfully updated with ID: " + updated.getProductId());
        response.put("data", updated);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllProducts() {
        java.util.List<ProductDetailsDto> products = pharmaProductService.getAllProducts();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Products retrieved successfully");
        response.put("count", products.size());
        response.put("data", products);
        return ResponseEntity.ok(response);
    }

    // API 1: products of the current pharmacy with stock + expiry status, one page
    // at a time by product name. page is zero-based; size defaults to 20, max 100.
    // Filters (all optional): search (product / brand name, ignoring case, spaces
    // and punctuation), categoryId, status, manufacturer, stockLevel,
    // expiryWithinDays, hasExpired, hasNearExpiry; see ProductStockSummaryFilter.
    // count is the total across all pages; data holds this page's rows.
    @GetMapping("/stock-summary")
    public ResponseEntity<Map<String, Object>> getProductStockSummaries(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @ModelAttribute ProductStockSummaryFilter filter) {
        PageResponse<ProductStockSummaryDto> summaries =
                pharmaProductService.getProductStockSummaries(page, size, filter);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product stock summaries retrieved successfully");
        response.put("count", summaries.getTotalElements());
        response.put("data", summaries.getContent());
        response.put("page", summaries.getPage());
        response.put("size", summaries.getSize());
        response.put("totalPages", summaries.getTotalPages());
        return ResponseEntity.ok(response);
    }

    // Category and manufacturer choices for the stock-summary filters, from the
    // products at the current location.
    @GetMapping("/stock-summary/filter-options")
    public ResponseEntity<Map<String, Object>> getProductStockFilterOptions() {
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Stock summary filter options retrieved successfully");
        response.put("data", pharmaProductService.getProductStockFilterOptions());
        return ResponseEntity.ok(response);
    }

    // API 1 (org catalog): one page of the caller's organization's products (org derived
    // from the authenticated user), each with the stock held at the caller's current
    // location (pharmacy or warehouse, from the header), ordered by stock descending.
    // Products with no stock at that location still appear (stock 0). Backs the
    // Goods Receipt product dropdown, which loads 10 at a time as it scrolls.
    // page is zero-based; size defaults to 20, max 100; search (optional) matches
    // product name, brand name and product id, ignoring case, spaces and punctuation.
    // count is the total across all pages; data holds this page's rows.
    @GetMapping("/stock-summary/organization")
    public ResponseEntity<Map<String, Object>> getProductStockSummariesByOrganization(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search) {
        PageResponse<ProductStockSummaryDto> summaries =
                pharmaProductService.getProductStockSummariesByOrganization(page, size, search);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product stock summaries retrieved successfully");
        response.put("count", summaries.getTotalElements());
        response.put("data", summaries.getContent());
        response.put("page", summaries.getPage());
        response.put("size", summaries.getSize());
        response.put("totalPages", summaries.getTotalPages());
        return ResponseEntity.ok(response);
    }

    // Pre-onboard duplicate check for the frontend: is there already a product with the
    // same name, brand and HSN in the caller's organization? (org derived from the user)
    @GetMapping("/exists")
    public ResponseEntity<Map<String, Object>> productExists(
            @RequestParam String productName,
            @RequestParam(required = false) String brandName,
            @RequestParam(required = false) String hsnNo) {
        boolean exists = pharmaProductService
                .productExistsForOrganization(productName, brandName, hsnNo);
        Map<String, Object> response = new HashMap<>();
        response.put("exists", exists);
        response.put("message", exists
                ? "A product with the same name, brand and HSN already exists for this organization"
                : "No matching product found");
        return ResponseEntity.ok(response);
    }

    // Dashboard KPI: product counts bucketed by nearest in-stock expiry
    @GetMapping("/expiry-kpi")
    public ResponseEntity<Map<String, Object>> getExpiryKpi() {
        ProductExpiryKpiDto kpi = pharmaProductService.getExpiryKpi();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Expiry KPI retrieved successfully");
        response.put("data", kpi);
        return ResponseEntity.ok(response);
    }

    // Dashboard KPI: in-stock batch counts bucketed independently by each batch's expiry
    @GetMapping("/batch-expiry-kpi")
    public ResponseEntity<Map<String, Object>> getBatchExpiryKpi() {
        BatchExpiryKpiDto kpi = pharmaProductService.getBatchExpiryKpi();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Batch expiry KPI retrieved successfully");
        response.put("data", kpi);
        return ResponseEntity.ok(response);
    }

    // All batches of the pharmacy with product, packaging, stock and pricing.
    // ?batchNumber= narrows it to batches whose number contains that text.
    @GetMapping("/batches")
    public ResponseEntity<Map<String, Object>> getAllBatches(
            @RequestParam(required = false) String batchNumber) {
        List<BatchStockDto> batches = batchNumber == null || batchNumber.isBlank()
                ? pharmaProductService.getAllBatches()
                : pharmaProductService.searchBatchesByBatchNumber(batchNumber);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Batches retrieved successfully");
        response.put("count", batches.size());
        response.put("data", batches);
        return ResponseEntity.ok(response);
    }

    // Batches available at a specific pharmacy (must belong to the caller's
    // organization) — used when the pharmacy being picked from (e.g. the source of a
    // pharmacy-to-pharmacy transfer) differs from the caller's currently active pharmacy.
    @GetMapping("/batches/pharmacy/{pharmacyId}")
    public ResponseEntity<Map<String, Object>> getBatchesForPharmacy(@PathVariable String pharmacyId) {
        List<BatchStockDto> batches = pharmaProductService.getBatchesForPharmacy(pharmacyId);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Batches retrieved successfully");
        response.put("count", batches.size());
        response.put("data", batches);
        return ResponseEntity.ok(response);
    }

    // One batch with the same detail as the listing
    @GetMapping("/batch/{batchId}")
    public ResponseEntity<Map<String, Object>> getBatchById(@PathVariable String batchId) {
        BatchStockDto batch = pharmaProductService.getBatchById(batchId);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Batch retrieved successfully");
        response.put("data", batch);
        return ResponseEntity.ok(response);
    }

    // API 2: complete details of one product with batches grouped per package
    @GetMapping("/{productId}/details")
    public ResponseEntity<Map<String, Object>> getProductDetails(@PathVariable String productId) {
        ProductDetailResponseDto product = pharmaProductService.getProductDetails(productId);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product details retrieved successfully");
        response.put("data", product);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{productId}")
    public ResponseEntity<Map<String, Object>> getProductById(@PathVariable String productId) {
        ProductDetailsDto product = pharmaProductService.getProductById(productId);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product retrieved successfully");
        response.put("data", product);
        return ResponseEntity.ok(response);
    }

    // Add a new package (optionally with batches) to an existing product
    @PostMapping("/{productId}/package")
    public ResponseEntity<Map<String, Object>> addPackage(
            @PathVariable String productId,
            @RequestBody AddPackageRequest request) {
        ProductDetailResponseDto product = pharmaProductService.addPackage(productId, request);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Package added successfully");
        response.put("data", product);
        return ResponseEntity.ok(response);
    }

    // Add one or more batches to existing packages of a product
    @PostMapping("/{productId}/batch")
    public ResponseEntity<Map<String, Object>> addBatches(
            @PathVariable String productId,
            @RequestBody List<BatchDetailsDto> batches) {
        ProductDetailResponseDto product = pharmaProductService.addBatches(productId, batches);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Batches added successfully");
        response.put("data", product);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Map<String, Object>> deleteProduct(@PathVariable String productId) {
        pharmaProductService.deleteProduct(productId);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Product successfully deleted");
        return ResponseEntity.ok(response);
    }


    @GetMapping("/batchExists")
    public ResponseEntity<?> checkBatchNumberExists(
            @RequestParam String batchNumber,
            @RequestParam String productId,
            @RequestParam String packagingId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        boolean exists = pharmaProductService.existsByBatchNumber(
                currentUser.getUser(),
                batchNumber,
                productId,
                packagingId
        );

        return ResponseEntity.ok(exists);
    }
}
