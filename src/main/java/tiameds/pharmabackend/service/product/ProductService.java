package tiameds.pharmabackend.service.product;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.product.AddPackageRequest;
import tiameds.pharmabackend.dto.product.BatchDetailsDto;
import tiameds.pharmabackend.dto.product.BatchStockDto;
import tiameds.pharmabackend.dto.product.ProductDetailResponseDto;
import tiameds.pharmabackend.dto.product.ProductDetailsDto;
import tiameds.pharmabackend.dto.product.ProductExpiryKpiDto;
import tiameds.pharmabackend.dto.product.BatchExpiryKpiDto;
import tiameds.pharmabackend.dto.product.ProductStockFilterOptionsDto;
import tiameds.pharmabackend.dto.product.ProductStockSummaryDto;
import tiameds.pharmabackend.dto.product.ProductStockSummaryFilter;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface ProductService {
    ProductDetailsDto onboardProduct(ProductDetailsDto dto);

    // Partial update of an existing product: only the fields/lists present on the dto
    // are applied, everything omitted (null) is left as it is.
    ProductDetailsDto updateProduct(String productId, ProductDetailsDto dto);
    java.util.List<ProductDetailsDto> getAllProducts();
    ProductDetailsDto getProductById(String productId);
    void deleteProduct(String productId);

    // API 1: products of the current pharmacy with stock + expiry status, one page
    // at a time by product name, narrowed by the filter (see ProductStockSummaryFilter).
    PageResponse<ProductStockSummaryDto> getProductStockSummaries(
            int page, int size, ProductStockSummaryFilter filter);

    // Category and manufacturer choices for the stock-summary filters.
    ProductStockFilterOptionsDto getProductStockFilterOptions();

    // API 1 (org catalog): one page of the caller's organization's products, each
    // with the stock held at the caller's current location, ordered by stock
    // descending. search (optional) matches product name, brand name and product id.
    PageResponse<ProductStockSummaryDto> getProductStockSummariesByOrganization(
            int page, int size, String search);

    // Pre-onboard duplicate check: true when a product with the same name, brand and HSN
    // already exists for the caller's organization (mirrors the onboard dedup guard).
    boolean productExistsForOrganization(String productName, String brandName, String hsnNo);

    // API 2: complete details of one product with batches grouped per package
    ProductDetailResponseDto getProductDetails(String productId);

    // Dashboard KPI: product counts bucketed by nearest in-stock expiry
    ProductExpiryKpiDto getExpiryKpi();

    // Dashboard KPI: in-stock batch counts bucketed independently by each batch's expiry
    BatchExpiryKpiDto getBatchExpiryKpi();

    // Add a new package (optionally with batches) to an existing product
    ProductDetailResponseDto addPackage(String productId, AddPackageRequest request);

    // Add one or more batches to existing packages of a product (each batch carries its packagingId)
    ProductDetailResponseDto addBatches(String productId, List<BatchDetailsDto> batches);

    // All batches of the current pharmacy with product, packaging, stock and pricing
    List<BatchStockDto> getAllBatches();

    // Batches of the current pharmacy or warehouse whose batch number contains the given text
    List<BatchStockDto> searchBatchesByBatchNumber(String batchNumber);

    // All batches of an arbitrary pharmacy (must belong to the caller's organization) —
    // for picking products against a pharmacy other than the caller's currently active one.
    List<BatchStockDto> getBatchesForPharmacy(String pharmacyId);

    // One batch with the same detail as the listing
    BatchStockDto getBatchById(String batchId);

    boolean existsByBatchNumber(
            UserDetails user,
            String batchNumber,
            String productId,
            String packagingId
    );
}
