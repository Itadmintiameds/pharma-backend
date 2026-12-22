package tiameds.pharmabackend.service.impl.purchase;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import tiameds.pharmabackend.context.LocationContext;
import tiameds.pharmabackend.context.LocationContextResolver;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.purchase.PurchaseDetailsDto;
import tiameds.pharmabackend.dto.purchase.PurchaseDto;
import tiameds.pharmabackend.dto.purchase.PurchaseListFilter;
import tiameds.pharmabackend.dto.purchase.PurchaseReturnedLineDto;
import tiameds.pharmabackend.entity.PharmacyDetails;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.entity.product.BatchDetails;
import tiameds.pharmabackend.entity.product.PackagingDetails;
import tiameds.pharmabackend.entity.product.ProductDetails;
import tiameds.pharmabackend.entity.purchase.Inventory;
import tiameds.pharmabackend.entity.purchase.InventoryAudit;
import tiameds.pharmabackend.entity.purchase.Purchase;
import tiameds.pharmabackend.entity.purchase.PurchaseDetails;
import tiameds.pharmabackend.entity.purchase.PurchaseReturnDetails;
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
import tiameds.pharmabackend.repository.purchase.PurchaseReturnDetailsRepository;
import tiameds.pharmabackend.repository.supplier.SupplierMasterRepository;
import tiameds.pharmabackend.repository.support.FuzzySearch;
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
import java.util.ArrayList;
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
    private final PurchaseReturnDetailsRepository purchaseReturnDetailsRepository;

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
    public PageResponse<PurchaseDto> getPurchasePage(
            UserDetails user, int page, int size, PurchaseListFilter filter) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        // Same access rule as getAllPurchases: a pharmacy caller must be assigned
        // to the pharmacy; a warehouse caller sees its warehouse's purchases.
        if (!location.isWarehouse()) {
            boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                    location.getLocationId(),
                    persistentUser.getUserId());

            if (!valid) {
                throw new RuntimeException("You are not authorized to use this pharmacy.");
            }
        }

        PurchaseListFilter f = filter != null ? filter : new PurchaseListFilter();

        // Newest purchase first; the id makes the order stable across pages.
        Page<Purchase> purchasePage = purchaseRepository.findAll(
                purchaseListSpec(
                        location.isWarehouse() ? "warehouseId" : "pharmacyId",
                        location.getLocationId(),
                        FuzzySearch.normalize(f.getSearch()),
                        f.getSupplierId(),
                        parsePaymentTypeFilter(f.getPaymentType()),
                        parseReturnStatusFilter(f.getReturnStatus()),
                        f.getFromDate(),
                        f.getToDate()),
                PageResponse.request(page, size, Sort.by(Sort.Direction.DESC, "purchaseId")));

        List<Purchase> pageRows = purchasePage.getContent();

        if (pageRows.isEmpty()) {
            return PageResponse.of(purchasePage, List.of());
        }

        // Lines (with product and batch) for this page only, in one query. The
        // purchases are already managed, so this fills in their line collections
        // and the rows are mapped in page order.
        purchaseRepository.findAllByIdInWithDetails(
                pageRows.stream().map(Purchase::getPurchaseId).toList());

        List<PurchaseDto> content = pageRows.stream()
                .map(PurchaseMapper::toDto)
                .collect(Collectors.toList());

        // Stock on hand and outstanding figures for this page's purchases only.
        applyAvailableStock(content, location);
        purchaseOutstandingCalculator.applyToPurchases(content);
        applyReturnedLines(content, location);

        return PageResponse.of(purchasePage, content);
    }

    // Sets returnedLines on each row: per product + batch, what has already
    // gone back to the supplier, in one grouped query for the whole page. A
    // purchase with nothing returned gets an empty list.
    private void applyReturnedLines(List<PurchaseDto> purchases, LocationContext location) {

        Map<Long, List<PurchaseReturnedLineDto>> byPurchase = new HashMap<>();

        for (Object[] row : purchaseReturnDetailsRepository.sumReturnedByPurchaseProductAndBatch(
                purchases.stream().map(PurchaseDto::getPurchaseId).toList(),
                location.isWarehouse(),
                location.getLocationId())) {

            byPurchase.computeIfAbsent((Long) row[0], id -> new ArrayList<>())
                    .add(new PurchaseReturnedLineDto(
                            (String) row[1],
                            (String) row[2],
                            row[3] != null ? ((Number) row[3]).longValue() : 0L,
                            row[4] != null ? ((Number) row[4]).longValue() : 0L));
        }

        purchases.forEach(p -> p.setReturnedLines(
                byPurchase.getOrDefault(p.getPurchaseId(), List.of())));
    }

    private static boolean isAllFilter(String value) {
        String letters = FuzzySearch.normalize(value);
        return letters.isEmpty()
                || letters.equals("all")
                || letters.equals("allpaymenttypes")
                || letters.equals("allreturnstatuses");
    }

    // "Cash" / "Credit", case-insensitive; null for no filter.
    private static String parsePaymentTypeFilter(String paymentType) {

        if (isAllFilter(paymentType)) {
            return null;
        }

        return switch (FuzzySearch.normalize(paymentType)) {
            case "cash" -> "CASH";
            case "credit" -> "CREDIT";
            default -> throw new IllegalArgumentException("Unknown payment type: " + paymentType);
        };
    }

    // The picker's labels or the constant names, case-insensitive; null for no
    // filter.
    private static ReturnStatus parseReturnStatusFilter(String returnStatus) {

        if (isAllFilter(returnStatus)) {
            return null;
        }

        return switch (FuzzySearch.normalize(returnStatus)) {
            case "notreturned" -> ReturnStatus.NOT_RETURNED;
            case "partiallyreturned" -> ReturnStatus.PARTIALLY_RETURNED;
            case "fullyreturned" -> ReturnStatus.FULLY_RETURNED;
            default -> throw new IllegalArgumentException("Unknown return status: " + returnStatus);
        };
    }

    /**
     * Return status of a purchase, as the purchase return picker works it out
     * (utils/purchaseReturnTotals.ts deriveReturnStatus), so that filtering in
     * the database gives the rows the picker used to show.
     *
     * <p>For each purchase line, the returned quantity and free quantity are the
     * sums over the return lines with the same product and batch (see
     * {@link #countableReturnLine} for which count). Then:
     * <ul>
     *   <li>Not Returned: no line has anything returned (a purchase with no
     *       lines included).</li>
     *   <li>Fully Returned: something is returned and every line has its
     *       quantity and its free quantity returned in full.</li>
     *   <li>Partially Returned: something is returned and some line still has
     *       quantity or free quantity left.</li>
     * </ul>
     *
     * <p>This is not the stored Purchase.returnStatus, which counts confirmed
     * returns only.
     */
    private static Predicate returnStatusPredicate(
            ReturnStatus status,
            Root<Purchase> root,
            CriteriaQuery<?> query,
            CriteriaBuilder cb,
            String locationColumn,
            String locationId) {

        // Some line has something returned. Quantities are never negative, so
        // a positive sum means some return line is positive.
        Subquery<Long> anyReturned = query.subquery(Long.class);
        Root<PurchaseDetails> line = anyReturned.from(PurchaseDetails.class);
        Root<PurchaseReturnDetails> returnLine = anyReturned.from(PurchaseReturnDetails.class);
        Join<?, ?> purchaseReturn = returnLine.join("purchaseReturn");
        anyReturned.select(cb.literal(1L)).where(
                cb.equal(line.get("purchase"), root),
                cb.equal(purchaseReturn.get("purchase"), root),
                cb.equal(returnLine.get("product"), line.get("product")),
                cb.equal(returnLine.get("batch"), line.get("batch")),
                countableReturnLine(cb, returnLine, purchaseReturn, locationColumn, locationId),
                cb.or(
                        cb.gt(cb.coalesce(returnLine.<Long>get("purchaseReturnQuantity"), 0L), 0L),
                        cb.gt(cb.coalesce(returnLine.<Long>get("freeReturnQuantity"), 0L), 0L)));

        if (status == ReturnStatus.NOT_RETURNED) {
            return cb.not(cb.exists(anyReturned));
        }

        // Some line still has quantity or free quantity left to return.
        Subquery<Long> openLine = query.subquery(Long.class);
        Root<PurchaseDetails> open = openLine.from(PurchaseDetails.class);
        openLine.select(cb.literal(1L)).where(
                cb.equal(open.get("purchase"), root),
                cb.or(
                        cb.lt(
                                returnedSum(openLine, cb, root, open, "purchaseReturnQuantity",
                                        locationColumn, locationId),
                                cb.coalesce(open.<Long>get("purchaseQuantity"), 0L)),
                        cb.lt(
                                returnedSum(openLine, cb, root, open, "freeReturnQuantity",
                                        locationColumn, locationId),
                                cb.coalesce(open.<Long>get("freeQuantity"), 0L))));

        return status == ReturnStatus.FULLY_RETURNED
                ? cb.and(cb.exists(anyReturned), cb.not(cb.exists(openLine)))
                : cb.and(cb.exists(anyReturned), cb.exists(openLine));
    }

    // Sum of one quantity column over the return lines matching a purchase
    // line's product and batch, 0 when there are none.
    private static Expression<Long> returnedSum(
            Subquery<Long> parent,
            CriteriaBuilder cb,
            Root<Purchase> purchase,
            Root<PurchaseDetails> line,
            String quantityColumn,
            String locationColumn,
            String locationId) {

        Subquery<Long> sum = parent.subquery(Long.class);
        Root<PurchaseReturnDetails> returnLine = sum.from(PurchaseReturnDetails.class);
        Join<?, ?> purchaseReturn = returnLine.join("purchaseReturn");
        sum.select(cb.coalesce(cb.sum(returnLine.<Long>get(quantityColumn)), 0L)).where(
                cb.equal(purchaseReturn.get("purchase"), purchase),
                cb.equal(returnLine.get("product"), line.get("product")),
                cb.equal(returnLine.get("batch"), line.get("batch")),
                countableReturnLine(cb, returnLine, purchaseReturn, locationColumn, locationId));
        return sum;
    }

    // Which return lines count, as in sumReturnedByPurchaseProductAndBatch: a
    // return of the same location that is not a deleted draft (any status), and
    // the line's current revision.
    private static Predicate countableReturnLine(
            CriteriaBuilder cb,
            Root<PurchaseReturnDetails> returnLine,
            Join<?, ?> purchaseReturn,
            String locationColumn,
            String locationId) {

        return cb.and(
                cb.equal(purchaseReturn.get(locationColumn), locationId),
                cb.or(
                        cb.isNull(purchaseReturn.get("isDraftDeleted")),
                        cb.isFalse(purchaseReturn.get("isDraftDeleted"))),
                cb.or(
                        cb.isNull(returnLine.get("isActive")),
                        cb.isTrue(returnLine.get("isActive"))));
    }

    // Purchases of one location (locationColumn is pharmacyId or warehouseId),
    // optionally narrowed by a search over the fields the list screen searched:
    // supplier name, invoice no., GRN no., payment type, invoice date (as
    // dd-mm-yyyy) and the product name / batch number on any line. Supplier is
    // fetched with the rows (one per purchase, so paging stays in the database)
    // and plain-joined in the count query; lines are matched with EXISTS so a
    // purchase with two matching lines is counted once.
    //
    // The other filters: supplier id; payment type (CREDIT matches CREDIT in
    // any case, CASH every other purchase, a blank one included); return status
    // (see returnStatusPredicate); and invoice date between fromDate and toDate,
    // both days included, keeping a purchase with no invoice date.
    private static Specification<Purchase> purchaseListSpec(
            String locationColumn,
            String locationId,
            String term,
            Long supplierId,
            String paymentType,
            ReturnStatus returnStatus,
            LocalDate fromDate,
            LocalDate toDate) {

        return (root, query, cb) -> {

            boolean countQuery = Long.class.equals(query.getResultType())
                    || long.class.equals(query.getResultType());

            Join<?, ?> supplier = countQuery
                    ? root.join("supplier", JoinType.LEFT)
                    : (Join<?, ?>) root.fetch("supplier", JoinType.LEFT);

            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(root.get(locationColumn), locationId));

            if (!term.isEmpty()) {
                Subquery<Long> lineMatch = query.subquery(Long.class);
                Root<PurchaseDetails> line = lineMatch.from(PurchaseDetails.class);
                Join<?, ?> product = line.join("product", JoinType.LEFT);
                Join<?, ?> batch = line.join("batch", JoinType.LEFT);
                lineMatch.select(cb.literal(1L)).where(
                        cb.equal(line.get("purchase"), root),
                        FuzzySearch.anyContains(
                                cb,
                                term,
                                product.get("productName"),
                                batch.get("batchNumber")));

                predicates.add(cb.or(
                        FuzzySearch.anyContains(
                                cb,
                                term,
                                supplier.get("supplierName"),
                                root.get("invoiceNo"),
                                root.get("grnNo"),
                                root.get("paymentType"),
                                cb.function("to_char", String.class,
                                        root.get("invoiceDate"), cb.literal("DD-MM-YYYY"))),
                        cb.exists(lineMatch)));
            }

            if (supplierId != null) {
                predicates.add(cb.equal(supplier.get("supplierId"), supplierId));
            }

            if (paymentType != null) {
                Predicate credit = cb.equal(
                        cb.upper(cb.coalesce(root.<String>get("paymentType"), "")), "CREDIT");
                predicates.add("CREDIT".equals(paymentType) ? credit : cb.not(credit));
            }

            if (returnStatus != null) {
                predicates.add(returnStatusPredicate(
                        returnStatus, root, query, cb, locationColumn, locationId));
            }

            if (fromDate != null) {
                predicates.add(cb.or(
                        cb.isNull(root.get("invoiceDate")),
                        cb.greaterThanOrEqualTo(
                                root.<LocalDateTime>get("invoiceDate"), fromDate.atStartOfDay())));
            }

            if (toDate != null) {
                predicates.add(cb.or(
                        cb.isNull(root.get("invoiceDate")),
                        cb.lessThan(
                                root.<LocalDateTime>get("invoiceDate"),
                                toDate.plusDays(1).atStartOfDay())));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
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