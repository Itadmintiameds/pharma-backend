package tiameds.pharmabackend.service.impl.purchase;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import tiameds.pharmabackend.context.LocationContext;
import tiameds.pharmabackend.context.LocationContextResolver;
import tiameds.pharmabackend.dto.purchase.PurchaseDetailsDto;
import tiameds.pharmabackend.dto.purchase.PurchaseDto;
import tiameds.pharmabackend.entity.PharmacyDetails;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.entity.product.BatchDetails;
import tiameds.pharmabackend.entity.product.PackagingDetails;
import tiameds.pharmabackend.entity.product.ProductDetails;
import tiameds.pharmabackend.entity.purchase.Inventory;
import tiameds.pharmabackend.entity.purchase.InventoryAudit;
import tiameds.pharmabackend.entity.purchase.Purchase;
import tiameds.pharmabackend.entity.purchase.PurchaseDetails;
import tiameds.pharmabackend.entity.supplier.SupplierMaster;
import tiameds.pharmabackend.enums.LocationType;
import tiameds.pharmabackend.enums.ReturnStatus;
import tiameds.pharmabackend.enums.StockMovement;
import tiameds.pharmabackend.enums.TransactionType;
import tiameds.pharmabackend.mapper.purchase.PurchaseMapper;
import tiameds.pharmabackend.repository.PharmacyDetailsRepository;
import tiameds.pharmabackend.repository.UserDetailsRepository;
import tiameds.pharmabackend.repository.product.BatchDetailsRepository;
import tiameds.pharmabackend.repository.product.ProductDetailsRepository;
import tiameds.pharmabackend.repository.purchase.InventoryAuditRepository;
import tiameds.pharmabackend.repository.purchase.InventoryRepository;
import tiameds.pharmabackend.repository.purchase.PurchaseRepository;
import tiameds.pharmabackend.repository.supplier.SupplierMasterRepository;
import tiameds.pharmabackend.entity.warehouse.StockIndent;
import tiameds.pharmabackend.repository.warehouse.StockIndentRepository;
import tiameds.pharmabackend.repository.warehouse.WarehouseInventoryRepository;
import tiameds.pharmabackend.repository.warehouse.WarehouseRepository;
import tiameds.pharmabackend.service.impl.warehouse.stock.InventoryAdjusters;
import tiameds.pharmabackend.service.purchase.PurchaseService;
import tiameds.pharmabackend.service.warehouse.stock.InventoryAdjuster;
import tiameds.pharmabackend.service.warehouse.stock.StockAdjustment;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class PurchaseServiceImpl implements PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final PharmacyDetailsRepository pharmacyDetailsRepository;
    private final SupplierMasterRepository supplierMasterRepository;
    private final ProductDetailsRepository pharmaProductDetailsRepository;
    private final BatchDetailsRepository pharmaBatchDetailsRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryAuditRepository inventoryAuditRepository;
    private final LocationContextResolver locationContextResolver;
    private final InventoryAdjusters adjusters;
    private final WarehouseRepository warehouseRepository;
    private final WarehouseInventoryRepository warehouseInventoryRepository;
    private final PurchaseOutstandingCalculator purchaseOutstandingCalculator;
    private final StockIndentRepository stockIndentRepository;

    private static final String STOCK_INDENT_CLOSED = "CLOSED";
    private static final String STOCK_INDENT_COMPLETED = "COMPLETED";
    private static final String STOCK_INDENT_PENDING = "PENDING";
    private static final String STOCK_INDENT_PURCHASED = "PURCHASED";


    @Override
    public PurchaseDto createPurchase(PurchaseDto purchaseDto, UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // One decision point: a warehouse manager buys into their warehouse,
        // everyone else buys into their selected pharmacy.
        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (location.isWarehouse()) {
            return createWarehousePurchase(purchaseDto, persistentUser, location.getLocationId());
        }

        return createPharmacyPurchase(purchaseDto, persistentUser, location.getLocationId());
    }

    private PurchaseDto createPharmacyPurchase(
            PurchaseDto purchaseDto,
            UserDetails persistentUser,
            String pharmacyId) {

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        PharmacyDetails pharmacy = pharmacyDetailsRepository.findById(pharmacyId)
                .orElseThrow(() -> new RuntimeException("Pharmacy not found"));

        Purchase purchase = PurchaseMapper.toEntity(purchaseDto);

        purchase.setPharmacyId(pharmacyId);

        SupplierMaster supplier = supplierMasterRepository.findById(purchaseDto.getSupplierId())
                .orElseThrow(() -> new RuntimeException("Supplier not found"));

        purchase.setSupplier(supplier);

        if (purchase.getPurchaseDetails() != null) {

            for (int i = 0; i < purchase.getPurchaseDetails().size(); i++) {

                PurchaseDetails detail = purchase.getPurchaseDetails().get(i);
                var dto = purchaseDto.getPurchaseDetails().get(i);

                ProductDetails product = pharmaProductDetailsRepository
                        .findById(dto.getProductId())
                        .orElseThrow(() ->
                                new RuntimeException("Product not found: " + dto.getProductId()));

                BatchDetails batch = pharmaBatchDetailsRepository
                        .findById(dto.getBatchId())
                        .orElseThrow(() ->
                                new RuntimeException("Batch not found: " + dto.getBatchId()));

                detail.setProduct(product);
                detail.setBatch(batch);

                // Stock arriving here also maps the product to this pharmacy so it shows
                // in the pharmacy's product/stock views (mirrors mapProductToWarehouse in
                // WarehouseInventoryAdjuster.increment).
                mapProductToPharmacy(product, pharmacy);
            }
        }

        applyStockIndent(purchase, purchaseDto.getStockIndentId(), null);

        purchase.setGrnNo(generateGrnNo(pharmacyId));
        purchase.setCreatedBy(String.valueOf(persistentUser.getUserId()));
        purchase.setCreatedAt(LocalDateTime.now());
        purchase.setModifiedBy(null);
        purchase.setModifiedAt(null);

        // Return status is ours to set, never the caller's: nothing has been sent
        // back at the moment a purchase is booked.
        purchase.setReturnStatus(ReturnStatus.NOT_RETURNED);

        if (purchase.getPurchaseDetails() != null) {

            for (PurchaseDetails detail : purchase.getPurchaseDetails()) {

                detail.setPurchase(purchase);
                detail.setCreatedBy(String.valueOf(persistentUser.getUserId()));
                detail.setCreatedAt(LocalDateTime.now());
                detail.setModifiedBy(null);
                detail.setModifiedAt(null);
                detail.setReturnDetailsStatus(ReturnStatus.NOT_RETURNED);
            }
        }

        Purchase savedPurchase = purchaseRepository.save(purchase);

        if (savedPurchase.getPurchaseDetails() != null) {

            for (PurchaseDetails detail : savedPurchase.getPurchaseDetails()) {

                ProductDetails product = detail.getProduct();
                BatchDetails batch = detail.getBatch();
                PackagingDetails packaging = batch.getPackagingDetails();

                Long purchaseQty = detail.getPurchaseQuantity() != null
                        ? detail.getPurchaseQuantity()
                        : 0L;

                // Free units are supplied in the same unit as the purchase
                // quantity, so they convert the same way.
                Long freeQty = detail.getFreeQuantity() != null
                        ? detail.getFreeQuantity()
                        : 0L;

                Long purchaseUnitContains = (packaging != null
                        && packaging.getPurchaseUnitContains() != null)
                        ? packaging.getPurchaseUnitContains()
                        : 1L;

                // Stock in smallest units, free stock included
                Long stockQty = (purchaseQty + freeQty) * purchaseUnitContains;

                // BUG FIX: the lookup must be scoped to THIS pharmacy. The product catalog
                // is shared org-wide, so an unscoped (product, packaging, batch) lookup found
                // another pharmacy's inventory row and incremented it. Scope by pharmacy so
                // each pharmacy keeps its own stock row (matches the table's unique key
                // pharmacy_id + product_id + packaging_id + batch_id).
                // OLD (unscoped, leaked stock across pharmacies):
                // Inventory inventory = inventoryRepository
                //         .findByProductAndPackagingAndBatch(product, packaging, batch)
                //         .orElse(null);
                Inventory inventory = inventoryRepository
                        .findByPharmacy_PharmacyIdAndProductAndPackagingAndBatch(
                                pharmacyId, product, packaging, batch)
                        .orElse(null);

                if (inventory == null) {

                    inventory = new Inventory();

                    inventory.setPharmacy(pharmacy);
                    inventory.setProduct(product);
                    inventory.setPackaging(packaging);
                    inventory.setBatch(batch);

                    inventory.setTotalStock(stockQty);

                    inventory.setCreatedBy(String.valueOf(persistentUser.getUserId()));
                    inventory.setCreatedAt(LocalDateTime.now());
                    inventory.setModifiedBy(null);
                    inventory.setModifiedAt(null);

                } else {

                    // Populate pharmacy if older inventory records don't have it
                    if (inventory.getPharmacy() == null) {
                        inventory.setPharmacy(pharmacy);
                    }

                    Long currentStock = inventory.getTotalStock() != null
                            ? inventory.getTotalStock()
                            : 0L;

                    inventory.setTotalStock(currentStock + stockQty);

                    inventory.setModifiedBy(String.valueOf(persistentUser.getUserId()));
                    inventory.setModifiedAt(LocalDateTime.now());
                }

                inventory = inventoryRepository.save(inventory);


                InventoryAudit audit = new InventoryAudit();

                audit.setInventory(inventory);
                audit.setPharmacy(pharmacy);
                audit.setPurchaseDetails(detail);
                audit.setStockMovement(StockMovement.IN);
                audit.setTransactionType(TransactionType.PURCHASE);
                audit.setChangeStock(stockQty);
                audit.setRemainingStock(inventory.getTotalStock());
                audit.setChangedBy(String.valueOf(persistentUser.getUserId()));
                audit.setChangedAt(LocalDateTime.now());

                inventoryAuditRepository.save(audit);
            }
        }

        return PurchaseMapper.toDto(savedPurchase);
    }


    /**
     * Links the purchase to an optional Stock Indent. The destination pharmacy is
     * always taken from the indent itself, never from the request. Rejects an
     * indent that is closed/completed, already linked to another purchase, or (for
     * a warehouse purchase) raised against a different warehouse.
     */
    private void applyStockIndent(Purchase purchase, Long stockIndentId, String warehouseId) {

        if (stockIndentId == null) {
            purchase.setStockIndentId(null);
            purchase.setDestinationPharmacyId(null);
            return;
        }

        StockIndent indent = stockIndentRepository.findById(stockIndentId)
                .orElseThrow(() -> new RuntimeException("Stock Indent not found: " + stockIndentId));

        String status = indent.getStockIndentStatus() == null
                ? ""
                : indent.getStockIndentStatus().toUpperCase();
        if (STOCK_INDENT_CLOSED.equals(status) || STOCK_INDENT_COMPLETED.equals(status)) {
            throw new RuntimeException("Stock Indent " + indent.getStockIndentNo()
                    + " is " + status.toLowerCase() + " and cannot be linked to a purchase.");
        }

        if (warehouseId != null && !Objects.equals(warehouseId, indent.getToWarehouseId())) {
            throw new RuntimeException("Stock Indent " + indent.getStockIndentNo()
                    + " was not raised to this warehouse.");
        }

        if (purchaseRepository.existsByStockIndentId(stockIndentId)) {
            throw new RuntimeException("Stock Indent " + indent.getStockIndentNo()
                    + " is already linked to another purchase.");
        }

        purchase.setStockIndentId(stockIndentId);
        purchase.setDestinationPharmacyId(indent.getFromPharmacyId());

        // The indent's stock has now been bought in. Only a still-pending indent moves
        // to PURCHASED; one already (partially) allocated keeps that further status.
        // Runs in the purchase's transaction, so a failed purchase leaves it unchanged.
        if (status.isEmpty() || STOCK_INDENT_PENDING.equals(status)) {
            indent.setStockIndentStatus(STOCK_INDENT_PURCHASED);
            indent.setLastUpdatedOn(LocalDateTime.now());
            stockIndentRepository.save(indent);
        }
    }


    @Override
    public List<Long> getLinkedStockIndentIds(UserDetails user) {
        return purchaseRepository.findLinkedStockIndentIds();
    }


    private PurchaseDto createWarehousePurchase(
            PurchaseDto purchaseDto, UserDetails persistentUser, String warehouseId) {

        LocalDateTime now = LocalDateTime.now();
        String actor = String.valueOf(persistentUser.getUserId());

        Purchase purchase = PurchaseMapper.toEntity(purchaseDto);

        // Warehouse purchase: stock lands in the warehouse, not a pharmacy.
        // The warehouse comes from the manager's own binding, so it is already authorized.
        purchase.setPharmacyId(null);
        purchase.setWarehouseId(warehouseId);

        SupplierMaster supplier = supplierMasterRepository.findById(purchaseDto.getSupplierId())
                .orElseThrow(() -> new RuntimeException("Supplier not found"));

        purchase.setSupplier(supplier);

        // Product -> warehouse mapping now happens in WarehouseInventoryAdjuster.increment
        // (every stock-in maps the product to its location), so the explicit mapping here
        // is redundant and left commented for reference.
        // Warehouse warehouse = warehouseRepository.getReferenceById(warehouseId);

        if (purchase.getPurchaseDetails() != null) {

            for (int i = 0; i < purchase.getPurchaseDetails().size(); i++) {

                PurchaseDetails detail = purchase.getPurchaseDetails().get(i);
                var dto = purchaseDto.getPurchaseDetails().get(i);

                ProductDetails product = pharmaProductDetailsRepository
                        .findById(dto.getProductId())
                        .orElseThrow(() ->
                                new RuntimeException("Product not found: " + dto.getProductId()));

                BatchDetails batch = pharmaBatchDetailsRepository
                        .findById(dto.getBatchId())
                        .orElseThrow(() ->
                                new RuntimeException("Batch not found: " + dto.getBatchId()));

                detail.setProduct(product);
                detail.setBatch(batch);

                // Product -> warehouse mapping now handled by the adjuster's increment leg:
                // boolean alreadyMapped = product.getWarehouses().stream()
                //         .anyMatch(w -> warehouseId.equals(w.getWarehouseId()));
                // if (!alreadyMapped) {
                //     product.getWarehouses().add(warehouse);
                // }
            }
        }

        applyStockIndent(purchase, purchaseDto.getStockIndentId(), warehouseId);

        purchase.setGrnNo(generateGrnNoForWarehouse(warehouseId));
        purchase.setCreatedBy(actor);
        purchase.setCreatedAt(now);
        purchase.setModifiedBy(null);
        purchase.setModifiedAt(null);

        // Return status is ours to set, never the caller's: nothing has been sent
        // back at the moment a purchase is booked.
        purchase.setReturnStatus(ReturnStatus.NOT_RETURNED);

        if (purchase.getPurchaseDetails() != null) {

            for (PurchaseDetails detail : purchase.getPurchaseDetails()) {

                detail.setPurchase(purchase);
                detail.setCreatedBy(actor);
                detail.setCreatedAt(now);
                detail.setModifiedBy(null);
                detail.setModifiedAt(null);
                detail.setReturnDetailsStatus(ReturnStatus.NOT_RETURNED);
            }
        }

        Purchase savedPurchase = purchaseRepository.save(purchase);

        // Same LocationType-keyed adjuster the distribution flow uses; here the
        // location is a warehouse and the movement is a PURCHASE (stock-in only).
        InventoryAdjuster warehouseAdjuster = adjusters.of(LocationType.WAREHOUSE);

        if (savedPurchase.getPurchaseDetails() != null) {

            for (PurchaseDetails detail : savedPurchase.getPurchaseDetails()) {

                BatchDetails batch = detail.getBatch();
                PackagingDetails packaging = batch.getPackagingDetails();

                Long purchaseQty = detail.getPurchaseQuantity() != null
                        ? detail.getPurchaseQuantity()
                        : 0L;

                // Free units are supplied in the same unit as the purchase
                // quantity, so they convert the same way.
                Long freeQty = detail.getFreeQuantity() != null
                        ? detail.getFreeQuantity()
                        : 0L;

                Long purchaseUnitContains = (packaging != null
                        && packaging.getPurchaseUnitContains() != null)
                        ? packaging.getPurchaseUnitContains()
                        : 1L;

                // Stock in smallest units, free stock included
                Long stockQty = (purchaseQty + freeQty) * purchaseUnitContains;

                warehouseAdjuster.increment(new StockAdjustment(
                        warehouseId,
                        detail.getProduct(),
                        packaging,
                        batch,
                        stockQty,
                        TransactionType.PURCHASE,
                        null,      // no distribution line for a supplier purchase
                        detail,    // trace the stock-in back to this purchase line
                        actor,
                        now));
            }
        }

        return PurchaseMapper.toDto(savedPurchase);
    }


    @Override
    public List<PurchaseDto> getAllPurchases(UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (location.isWarehouse()) {

            List<PurchaseDto> purchases = purchaseRepository
                    .findByWarehouseId(location.getLocationId())
                    .stream()
                    .map(PurchaseMapper::toDto)
                    .collect(Collectors.toList());

            applyAvailableStock(purchases, location);
            purchaseOutstandingCalculator.applyToPurchases(purchases);

            return purchases;
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        List<PurchaseDto> purchases = purchaseRepository.findByPharmacyId(pharmacyId)
                .stream()
                .map(PurchaseMapper::toDto)
                .collect(Collectors.toList());

        applyAvailableStock(purchases, location);
        purchaseOutstandingCalculator.applyToPurchases(purchases);

        return purchases;
    }

    @Override
    public PurchaseDto getPurchaseById(Long purchaseId, UserDetails user) {

        if (purchaseId == null) {
            throw new RuntimeException("Purchase id is required");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        Purchase purchase = purchaseRepository.findById(purchaseId)
                .orElseThrow(() -> new RuntimeException("Purchase not found: " + purchaseId));

        // A purchase is only visible from the location it was raised at.
        if (location.isWarehouse()) {

            if (!location.getLocationId().equals(purchase.getWarehouseId())) {
                throw new RuntimeException("This purchase does not belong to your warehouse.");
            }

            PurchaseDto dto = PurchaseMapper.toDto(purchase);

            applyAvailableStock(List.of(dto), location);
            purchaseOutstandingCalculator.applyToPurchases(List.of(dto));

            return dto;
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        if (!pharmacyId.equals(purchase.getPharmacyId())) {
            throw new RuntimeException("This purchase does not belong to your pharmacy.");
        }

        PurchaseDto dto = PurchaseMapper.toDto(purchase);

        applyAvailableStock(List.of(dto), location);
        purchaseOutstandingCalculator.applyToPurchases(List.of(dto));

        return dto;
    }

    /**
     * Fills {@code availableStock} on every purchase line from live inventory.
     *
     * <p>Stock is not part of the purchase — it is the batch's current level at
     * the location that raised it, so it is read fresh rather than stored. One
     * grouped query covers the whole list instead of a lookup per line, and a
     * batch with no stock row reports 0 rather than null.
     */
    private void applyAvailableStock(List<PurchaseDto> purchases, LocationContext location) {

        if (purchases == null || purchases.isEmpty()) {
            return;
        }

        Set<String> batchIds = purchases.stream()
                .map(PurchaseDto::getPurchaseDetails)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .map(PurchaseDetailsDto::getBatchId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (batchIds.isEmpty()) {
            return;
        }

        List<Object[]> rows = location.isWarehouse()
                ? warehouseInventoryRepository.sumStockByBatchIds(location.getLocationId(), batchIds)
                : inventoryRepository.sumStockByBatchIds(location.getLocationId(), batchIds);

        Map<String, Long> stockByBatch = new HashMap<>();

        for (Object[] row : rows) {
            stockByBatch.put(
                    (String) row[0],
                    row[1] == null ? 0L : ((Number) row[1]).longValue());
        }

        for (PurchaseDto purchase : purchases) {

            if (purchase.getPurchaseDetails() == null) {
                continue;
            }

            for (PurchaseDetailsDto detail : purchase.getPurchaseDetails()) {
                detail.setAvailableStock(
                        stockByBatch.getOrDefault(detail.getBatchId(), 0L));
            }
        }
    }

    @Override
    public boolean checkInvoiceExists(
            Long supplierId,
            String invoiceNo,
            Integer year,
            UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // One decision point: a warehouse manager checks against their warehouse's
        // purchase book, everyone else against their selected pharmacy.
        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (supplierId == null) {
            throw new RuntimeException("Supplier is required");
        }

        if (invoiceNo == null || invoiceNo.isBlank()) {
            throw new RuntimeException("Invoice number is required");
        }

        if (year == null) {
            throw new RuntimeException("Invoice year is required");
        }

        if (location.isWarehouse()) {
            return purchaseRepository.existsBySupplierInvoiceNoAndYearForWarehouse(
                    location.getLocationId(),
                    supplierId,
                    invoiceNo.trim(),
                    year);
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        return purchaseRepository.existsBySupplierInvoiceNoAndYear(
                pharmacyId,
                supplierId,
                invoiceNo.trim(),
                year);
    }


    // Ensures the product is listed under this pharmacy so it shows in the pharmacy's
    // product/stock views. The product catalog is shared org-wide, so a purchase into a
    // pharmacy that doesn't yet carry the product must add it to the assortment.
    private void mapProductToPharmacy(ProductDetails product, PharmacyDetails pharmacy) {
        boolean mapped = product.getPharmacies().stream()
                .anyMatch(p -> pharmacy.getPharmacyId().equals(p.getPharmacyId()));
        if (!mapped) {
            product.getPharmacies().add(pharmacy);
        }
    }

    private String generateGrnNo(String pharmacyId) {

        int year = LocalDate.now().getYear();
        String prefix = "GRN-" + year + "-";

        List<String> latest = purchaseRepository.findLatestGrn(
                prefix,
                pharmacyId,
                PageRequest.of(0, 1)
        );

        int nextNumber = 1;

        if (!latest.isEmpty()) {

            String latestGrn = latest.get(0);

            String numberPart = latestGrn.substring(prefix.length());

            nextNumber = Integer.parseInt(numberPart) + 1;
        }

        return prefix + String.format("%05d", nextNumber);
    }

    private String generateGrnNoForWarehouse(String warehouseId) {

        int year = LocalDate.now().getYear();
        String prefix = "GRN-" + year + "-";

        List<String> latest = purchaseRepository.findLatestGrnByWarehouse(
                prefix,
                warehouseId,
                PageRequest.of(0, 1)
        );

        int nextNumber = 1;

        if (!latest.isEmpty()) {

            String latestGrn = latest.get(0);

            String numberPart = latestGrn.substring(prefix.length());

            nextNumber = Integer.parseInt(numberPart) + 1;
        }

        return prefix + String.format("%05d", nextNumber);
    }
}