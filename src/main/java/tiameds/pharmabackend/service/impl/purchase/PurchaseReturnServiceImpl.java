package tiameds.pharmabackend.service.impl.purchase;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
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
import tiameds.pharmabackend.dto.purchase.PurchaseReturnDto;
import tiameds.pharmabackend.dto.purchase.PurchaseReturnListFilter;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.entity.product.BatchDetails;
import tiameds.pharmabackend.entity.product.PackagingDetails;
import tiameds.pharmabackend.entity.product.ProductDetails;
import tiameds.pharmabackend.entity.purchase.Purchase;
import tiameds.pharmabackend.entity.purchase.PurchaseDetails;
import tiameds.pharmabackend.entity.purchase.PurchaseReturn;
import tiameds.pharmabackend.entity.purchase.PurchaseReturnDetails;
import tiameds.pharmabackend.enums.LocationType;
import tiameds.pharmabackend.enums.PurchaseReturnStatus;
import tiameds.pharmabackend.enums.ReturnStatus;
import tiameds.pharmabackend.enums.TransactionType;
import tiameds.pharmabackend.mapper.purchase.PurchaseReturnDetailsMapper;
import tiameds.pharmabackend.mapper.purchase.PurchaseReturnMapper;
import tiameds.pharmabackend.repository.PharmacyDetailsRepository;
import tiameds.pharmabackend.repository.UserDetailsRepository;
import tiameds.pharmabackend.repository.product.BatchDetailsRepository;
import tiameds.pharmabackend.repository.product.ProductDetailsRepository;
import tiameds.pharmabackend.repository.purchase.PurchaseRepository;
import tiameds.pharmabackend.repository.purchase.PurchaseReturnDetailsRepository;
import tiameds.pharmabackend.repository.purchase.PurchaseReturnRepository;
import tiameds.pharmabackend.repository.support.FuzzySearch;
import tiameds.pharmabackend.service.impl.warehouse.stock.InventoryAdjusters;
import tiameds.pharmabackend.service.purchase.PurchaseReturnService;
import tiameds.pharmabackend.service.warehouse.stock.InventoryAdjuster;
import tiameds.pharmabackend.service.warehouse.stock.StockAdjustment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class PurchaseReturnServiceImpl implements PurchaseReturnService {

    private final PurchaseReturnRepository purchaseReturnRepository;
    private final PurchaseReturnDetailsRepository purchaseReturnDetailsRepository;
    private final PurchaseRepository purchaseRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final PharmacyDetailsRepository pharmacyDetailsRepository;
    private final ProductDetailsRepository pharmaProductDetailsRepository;
    private final BatchDetailsRepository pharmaBatchDetailsRepository;
    private final LocationContextResolver locationContextResolver;
    private final InventoryAdjusters adjusters;
    private final PurchaseOutstandingCalculator purchaseOutstandingCalculator;

    @Override
    public PurchaseReturnDto createPurchaseReturn(PurchaseReturnDto purchaseReturnDto, UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Same decision point as a purchase: a warehouse manager returns against
        // their warehouse's purchases, everyone else against their selected pharmacy.
        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (location.isWarehouse()) {
            return createWarehousePurchaseReturn(purchaseReturnDto, persistentUser, location.getLocationId());
        }

        return createPharmacyPurchaseReturn(purchaseReturnDto, persistentUser, location.getLocationId());
    }

    private PurchaseReturnDto createPharmacyPurchaseReturn(
            PurchaseReturnDto purchaseReturnDto,
            UserDetails persistentUser,
            String pharmacyId) {

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        Purchase purchase = purchaseRepository.findById(purchaseReturnDto.getPurchaseId())
                .orElseThrow(() -> new RuntimeException(
                        "Purchase not found: " + purchaseReturnDto.getPurchaseId()));

        if (!pharmacyId.equals(purchase.getPharmacyId())) {
            throw new RuntimeException("This purchase does not belong to your pharmacy.");
        }

        PurchaseReturn purchaseReturn = PurchaseReturnMapper.toEntity(purchaseReturnDto);

        purchaseReturn.setPurchase(purchase);
        purchaseReturn.setPharmacyId(pharmacyId);
        purchaseReturn.setWarehouseId(null);
        purchaseReturn.setReturnNo(generateReturnNo(pharmacyId));

        PurchaseReturnStatus status = resolveCreateStatus(purchaseReturnDto.getStatus());
        purchaseReturn.setStatus(status);

        resolveReturnDetails(purchaseReturn, purchaseReturnDto);
        applyPurchaseDiscounts(purchaseReturn);

        String actor = String.valueOf(persistentUser.getUserId());
        LocalDateTime now = LocalDateTime.now();

        stampAuditFields(purchaseReturn, actor, now);

        // A draft is only a saved document: no stock leaves and no audit row is
        // written until it is confirmed.
        if (status == PurchaseReturnStatus.CONFIRMED) {
            decrementInventoryForReturn(purchaseReturn, LocationType.PHARMACY, pharmacyId, actor, now);
        }

        PurchaseReturn savedPurchaseReturn = purchaseReturnRepository.save(purchaseReturn);

        // Re-derived from every confirmed return against this purchase, so the
        // purchase and its lines always agree with what has actually gone back.
        recalculateReturnStatus(savedPurchaseReturn.getPurchase());

        return PurchaseReturnMapper.toDto(savedPurchaseReturn);
    }

    private PurchaseReturnDto createWarehousePurchaseReturn(
            PurchaseReturnDto purchaseReturnDto,
            UserDetails persistentUser,
            String warehouseId) {

        Purchase purchase = purchaseRepository.findById(purchaseReturnDto.getPurchaseId())
                .orElseThrow(() -> new RuntimeException(
                        "Purchase not found: " + purchaseReturnDto.getPurchaseId()));

        if (!warehouseId.equals(purchase.getWarehouseId())) {
            throw new RuntimeException("This purchase does not belong to your warehouse.");
        }

        PurchaseReturn purchaseReturn = PurchaseReturnMapper.toEntity(purchaseReturnDto);

        purchaseReturn.setPurchase(purchase);
        purchaseReturn.setPharmacyId(null);
        purchaseReturn.setWarehouseId(warehouseId);
        purchaseReturn.setReturnNo(generateReturnNoForWarehouse(warehouseId));

        PurchaseReturnStatus status = resolveCreateStatus(purchaseReturnDto.getStatus());
        purchaseReturn.setStatus(status);

        resolveReturnDetails(purchaseReturn, purchaseReturnDto);
        applyPurchaseDiscounts(purchaseReturn);

        String actor = String.valueOf(persistentUser.getUserId());
        LocalDateTime now = LocalDateTime.now();

        stampAuditFields(purchaseReturn, actor, now);

        // A draft is only a saved document: no stock leaves and no audit row is
        // written until it is confirmed.
        if (status == PurchaseReturnStatus.CONFIRMED) {
            decrementInventoryForReturn(purchaseReturn, LocationType.WAREHOUSE, warehouseId, actor, now);
        }

        PurchaseReturn savedPurchaseReturn = purchaseReturnRepository.save(purchaseReturn);

        // Re-derived from every confirmed return against this purchase, so the
        // purchase and its lines always agree with what has actually gone back.
        recalculateReturnStatus(savedPurchaseReturn.getPurchase());

        return PurchaseReturnMapper.toDto(savedPurchaseReturn);
    }

    @Override
    public List<PurchaseReturnDto> getAllPurchaseReturns(UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (location.isWarehouse()) {
            List<PurchaseReturnDto> returns = purchaseReturnRepository.findByWarehouseId(location.getLocationId())
                    .stream()
                    .map(PurchaseReturnMapper::toDto)
                    .collect(Collectors.toList());

            purchaseOutstandingCalculator.applyToReturns(returns);

            return returns;
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        List<PurchaseReturnDto> returns = purchaseReturnRepository.findByPharmacyId(pharmacyId)
                .stream()
                .map(PurchaseReturnMapper::toDto)
                .collect(Collectors.toList());

        purchaseOutstandingCalculator.applyToReturns(returns);

        return returns;
    }

    @Override
    public PageResponse<PurchaseReturnDto> getPurchaseReturnPage(
            UserDetails user, int page, int size, PurchaseReturnListFilter filter) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        // Same access rule as getAllPurchaseReturns: a pharmacy caller must be
        // assigned to the pharmacy; a warehouse caller sees its warehouse's returns.
        if (!location.isWarehouse()) {
            boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                    location.getLocationId(),
                    persistentUser.getUserId());

            if (!valid) {
                throw new RuntimeException("You are not authorized to use this pharmacy.");
            }
        }

        PurchaseReturnListFilter f = filter != null ? filter : new PurchaseReturnListFilter();

        // Newest first, the order the unpaged list comes back in.
        Page<PurchaseReturn> returnPage = purchaseReturnRepository.findAll(
                purchaseReturnListSpec(
                        location.isWarehouse() ? "warehouseId" : "pharmacyId",
                        location.getLocationId(),
                        FuzzySearch.normalize(f.getSearch()),
                        f.getSupplierId(),
                        isAll(f.getState()) ? null : f.getState().trim(),
                        parseStatusFilter(f.getStatus()),
                        f.getFromDate(),
                        f.getToDate()),
                PageResponse.request(page, size, Sort.by(Sort.Direction.DESC, "purchaseReturnId")));

        List<PurchaseReturn> pageRows = returnPage.getContent();

        if (pageRows.isEmpty()) {
            return PageResponse.of(returnPage, List.of());
        }

        // Lines (with product and batch) for this page only, in one query. The
        // returns are already managed, so this fills in their line collections
        // and the rows are mapped in page order.
        purchaseReturnRepository.findAllByIdInWithDetails(
                pageRows.stream().map(PurchaseReturn::getPurchaseReturnId).toList());

        List<PurchaseReturnDto> content = pageRows.stream()
                .map(PurchaseReturnMapper::toDto)
                .collect(Collectors.toList());

        // Outstanding figures for this page's purchases only.
        purchaseOutstandingCalculator.applyToReturns(content);

        return PageResponse.of(returnPage, content);
    }

    // "All" / "All States" / "All Status" / blank = no filter.
    private static boolean isAll(String value) {
        String letters = FuzzySearch.normalize(value);
        return letters.isEmpty()
                || letters.equals("all")
                || letters.equals("allstates")
                || letters.equals("allstatus");
    }

    // The list screen's status labels or the constant names, case-insensitive.
    private static PurchaseReturnStatus parseStatusFilter(String status) {

        if (isAll(status)) {
            return null;
        }

        return switch (FuzzySearch.normalize(status)) {
            case "draft" -> PurchaseReturnStatus.DRAFT;
            case "confirmed" -> PurchaseReturnStatus.CONFIRMED;
            case "cancelled", "canceled" -> PurchaseReturnStatus.CANCELLED;
            default -> throw new IllegalArgumentException("Unknown purchase return status: " + status);
        };
    }

    // Returns of one location (locationColumn is pharmacyId or warehouseId),
    // deleted drafts excluded, optionally narrowed by search, supplier, supplier
    // state, status and return date. Purchase and supplier are fetched with the
    // rows (one of each per return, so paging stays in the database) and
    // plain-joined in the count query.
    private static Specification<PurchaseReturn> purchaseReturnListSpec(
            String locationColumn,
            String locationId,
            String term,
            Long supplierId,
            String state,
            PurchaseReturnStatus status,
            LocalDate fromDate,
            LocalDate toDate) {

        return (root, query, cb) -> {

            boolean countQuery = Long.class.equals(query.getResultType())
                    || long.class.equals(query.getResultType());

            Join<?, ?> purchase;
            Join<?, ?> supplier;

            if (countQuery) {
                purchase = root.join("purchase", JoinType.LEFT);
                supplier = purchase.join("supplier", JoinType.LEFT);
            } else {
                purchase = (Join<?, ?>) root.fetch("purchase", JoinType.LEFT);
                supplier = (Join<?, ?>) purchase.fetch("supplier", JoinType.LEFT);
            }

            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(root.get(locationColumn), locationId));

            // A deleted draft is hidden from every list; older rows have a null flag.
            predicates.add(cb.or(
                    cb.isNull(root.get("isDraftDeleted")),
                    cb.isFalse(root.get("isDraftDeleted"))));

            if (!term.isEmpty()) {
                predicates.add(FuzzySearch.anyContains(
                        cb,
                        term,
                        root.get("returnNo"),
                        purchase.get("invoiceNo"),
                        supplier.get("supplierName")));
            }

            if (supplierId != null) {
                predicates.add(cb.equal(supplier.get("supplierId"), supplierId));
            }

            if (state != null) {
                predicates.add(cb.equal(cb.trim(supplier.<String>get("state")), state));
            }

            if (status == PurchaseReturnStatus.CONFIRMED) {
                // A row saved before the status column existed is shown as Confirmed.
                predicates.add(cb.or(
                        cb.equal(root.get("status"), status),
                        cb.isNull(root.get("status"))));
            } else if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            // As on the list screen, a return with no date is not dropped by the
            // date range.
            if (fromDate != null) {
                predicates.add(cb.or(
                        cb.isNull(root.get("purchaseReturnDate")),
                        cb.greaterThanOrEqualTo(
                                root.get("purchaseReturnDate"), fromDate.atStartOfDay())));
            }

            if (toDate != null) {
                predicates.add(cb.or(
                        cb.isNull(root.get("purchaseReturnDate")),
                        cb.lessThan(
                                root.get("purchaseReturnDate"), toDate.plusDays(1).atStartOfDay())));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    @Override
    public PurchaseReturnDto getPurchaseReturnById(Long purchaseReturnId, UserDetails user) {

        if (purchaseReturnId == null) {
            throw new RuntimeException("Purchase return id is required");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(purchaseReturnId)
                .orElseThrow(() -> new RuntimeException(
                        "Purchase return not found: " + purchaseReturnId));

        // A return is only visible from the location it was raised at.
        assertReturnBelongsToLocation(purchaseReturn, location, persistentUser);

        PurchaseReturnDto dto = PurchaseReturnMapper.toDto(purchaseReturn);

        purchaseOutstandingCalculator.applyToReturns(List.of(dto));

        return dto;
    }

    @Override
    public PurchaseReturnDto updatePurchaseReturn(
            Long purchaseReturnId,
            PurchaseReturnDto purchaseReturnDto,
            UserDetails user) {

        if (purchaseReturnId == null) {
            throw new RuntimeException("Purchase return id is required");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(purchaseReturnId)
                .orElseThrow(() -> new RuntimeException(
                        "Purchase return not found: " + purchaseReturnId));

        assertReturnBelongsToLocation(purchaseReturn, location, persistentUser);

        // Only a draft is still editable. Once a return is confirmed its stock has
        // already left, and once cancelled it is closed — editing either would put
        // the document and the inventory out of step.
        if (purchaseReturn.getStatus() != PurchaseReturnStatus.DRAFT) {
            throw new RuntimeException(
                    "Only a draft purchase return can be edited. This one is "
                            + purchaseReturn.getStatus() + ".");
        }

        if (Boolean.TRUE.equals(purchaseReturn.getIsDraftDeleted())) {
            throw new RuntimeException("This draft purchase return has been deleted.");
        }

        String actor = String.valueOf(persistentUser.getUserId());
        LocalDateTime now = LocalDateTime.now();

        // Deleting a draft only flags it; the row, its lines and its number are
        // kept. A draft has moved no stock and is not counted in the purchase's
        // return status, so there is nothing else to undo.
        if (Boolean.TRUE.equals(purchaseReturnDto.getIsDraftDeleted())) {
            purchaseReturn.setIsDraftDeleted(true);
            purchaseReturn.setModifiedBy(actor);
            purchaseReturn.setModifiedAt(now);

            return PurchaseReturnMapper.toDto(purchaseReturnRepository.save(purchaseReturn));
        }

        PurchaseReturnStatus requestedStatus = purchaseReturnDto.getStatus() != null
                ? purchaseReturnDto.getStatus()
                : PurchaseReturnStatus.DRAFT;

        if (requestedStatus == PurchaseReturnStatus.CANCELLED) {
            throw new RuntimeException(
                    "A purchase return cannot be cancelled through this endpoint.");
        }

        purchaseReturn.setTotalGrossAmount(purchaseReturnDto.getTotalGrossAmount());
        purchaseReturn.setTotalGstAmount(purchaseReturnDto.getTotalGstAmount());
        purchaseReturn.setTotalNetAmount(purchaseReturnDto.getTotalNetAmount());
        purchaseReturn.setEditReason(purchaseReturnDto.getEditReason());
        purchaseReturn.setModifiedBy(actor);
        purchaseReturn.setModifiedAt(now);

        replaceReturnDetails(purchaseReturn, purchaseReturnDto, actor, now);
        applyPurchaseDiscounts(purchaseReturn);

        purchaseReturn.setStatus(requestedStatus);

        // Confirming is the point the goods count as gone: this is the one place
        // an edit moves stock, and it can only happen on the DRAFT -> CONFIRMED
        // step guarded above, so a return can never be shipped out twice.
        if (requestedStatus == PurchaseReturnStatus.CONFIRMED) {

            LocationType locationType = location.isWarehouse()
                    ? LocationType.WAREHOUSE
                    : LocationType.PHARMACY;

            decrementInventoryForReturn(
                    purchaseReturn,
                    locationType,
                    location.getLocationId(),
                    actor,
                    now);
        }

        PurchaseReturn savedPurchaseReturn = purchaseReturnRepository.save(purchaseReturn);

        // Re-derived from every confirmed return against this purchase, so the
        // purchase and its lines always agree with what has actually gone back.
        recalculateReturnStatus(savedPurchaseReturn.getPurchase());

        return PurchaseReturnMapper.toDto(savedPurchaseReturn);
    }

    @Override
    public PurchaseReturnDto editPurchaseReturn(
            Long purchaseReturnId,
            PurchaseReturnDto purchaseReturnDto,
            UserDetails user) {

        if (purchaseReturnId == null) {
            throw new RuntimeException("Purchase return id is required");
        }

        if (purchaseReturnDto.getEditReason() == null || purchaseReturnDto.getEditReason().isBlank()) {
            throw new RuntimeException("Edit reason is required");
        }

        if (purchaseReturnDto.getPurchaseReturnDetails() == null
                || purchaseReturnDto.getPurchaseReturnDetails().isEmpty()) {
            throw new RuntimeException("At least one purchase return line is required");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(purchaseReturnId)
                .orElseThrow(() -> new RuntimeException(
                        "Purchase return not found: " + purchaseReturnId));

        assertReturnBelongsToLocation(purchaseReturn, location, persistentUser);

        if (purchaseReturn.getStatus() == PurchaseReturnStatus.CANCELLED) {
            throw new RuntimeException("A cancelled purchase return cannot be edited.");
        }

        if (Boolean.TRUE.equals(purchaseReturn.getIsDraftDeleted())) {
            throw new RuntimeException("A deleted draft purchase return cannot be edited.");
        }

        // Only a confirmed return has already taken stock out, so only then does
        // a quantity change have to be squared against inventory.
        boolean adjustStock = purchaseReturn.getStatus() == PurchaseReturnStatus.CONFIRMED;

        LocationType locationType = purchaseReturn.getWarehouseId() != null
                ? LocationType.WAREHOUSE
                : LocationType.PHARMACY;

        String locationId = purchaseReturn.getWarehouseId() != null
                ? purchaseReturn.getWarehouseId()
                : purchaseReturn.getPharmacyId();

        String actor = String.valueOf(persistentUser.getUserId());
        LocalDateTime now = LocalDateTime.now();

        Map<Long, PurchaseReturnDetails> currentById = purchaseReturn.getPurchaseReturnDetails()
                .stream()
                .filter(PurchaseReturnDetails::isCurrent)
                .collect(Collectors.toMap(PurchaseReturnDetails::getPurchaseReturnDetailId, d -> d));

        Set<Long> seen = new HashSet<>();
        List<PurchaseReturnDetails> revisions = new ArrayList<>();

        for (var lineDto : purchaseReturnDto.getPurchaseReturnDetails()) {

            Long detailId = lineDto.getPurchaseReturnDetailId();

            if (detailId == null) {
                throw new RuntimeException("purchaseReturnDetailId is required on every line");
            }

            if (!seen.add(detailId)) {
                throw new RuntimeException("Purchase return line " + detailId + " is sent more than once");
            }

            // Only the latest revision can be edited — editing a superseded row
            // would fork the line's history.
            PurchaseReturnDetails current = currentById.get(detailId);

            if (current == null) {
                throw new RuntimeException(
                        "Purchase return line " + detailId
                                + " is not a current line of this return");
            }

            // A field left out of the payload keeps its current value.
            Long newQty = lineDto.getPurchaseReturnQuantity() != null
                    ? lineDto.getPurchaseReturnQuantity()
                    : current.getPurchaseReturnQuantity();

            Long newFreeQty = lineDto.getFreeReturnQuantity() != null
                    ? lineDto.getFreeReturnQuantity()
                    : current.getFreeReturnQuantity();

            if (newQty != null && newQty < 0) {
                throw new RuntimeException("Return quantity cannot be negative on line " + detailId);
            }

            if (newFreeQty != null && newFreeQty < 0) {
                throw new RuntimeException("Free return quantity cannot be negative on line " + detailId);
            }

            BigDecimal newGross = lineDto.getGrossAmount() != null
                    ? lineDto.getGrossAmount()
                    : current.getGrossAmount();

            BigDecimal newGst = lineDto.getGstAmount() != null
                    ? lineDto.getGstAmount()
                    : current.getGstAmount();

            BigDecimal newNet = lineDto.getNetAmount() != null
                    ? lineDto.getNetAmount()
                    : current.getNetAmount();

            if (Objects.equals(newQty, current.getPurchaseReturnQuantity())
                    && Objects.equals(newFreeQty, current.getFreeReturnQuantity())
                    && sameAmount(newGross, current.getGrossAmount())
                    && sameAmount(newGst, current.getGstAmount())
                    && sameAmount(newNet, current.getNetAmount())) {
                continue;
            }

            PurchaseReturnDetails revision = newRevision(current, newQty, newFreeQty, actor, now);
            revision.setGrossAmount(newGross);
            revision.setGstAmount(newGst);
            revision.setNetAmount(newNet);

            current.setIsActive(false);
            current.setModifiedBy(actor);
            current.setModifiedAt(now);

            if (adjustStock) {
                adjustStockForRevision(current, revision, locationType, locationId, actor, now);
            }

            revisions.add(revision);
        }

        if (revisions.isEmpty()) {
            throw new RuntimeException("No changes to save");
        }

        purchaseReturn.getPurchaseReturnDetails().addAll(revisions);

        // A changed quantity changes the line's share of the purchase discount.
        applyPurchaseDiscounts(purchaseReturn);

        // Totals are taken as sent, like on create; a total left out of the
        // payload keeps its current value.
        if (purchaseReturnDto.getTotalGrossAmount() != null) {
            purchaseReturn.setTotalGrossAmount(purchaseReturnDto.getTotalGrossAmount());
        }
        if (purchaseReturnDto.getTotalGstAmount() != null) {
            purchaseReturn.setTotalGstAmount(purchaseReturnDto.getTotalGstAmount());
        }
        if (purchaseReturnDto.getTotalNetAmount() != null) {
            purchaseReturn.setTotalNetAmount(purchaseReturnDto.getTotalNetAmount());
        }

        purchaseReturn.setEditReason(purchaseReturnDto.getEditReason());
        purchaseReturn.setModifiedBy(actor);
        purchaseReturn.setModifiedAt(now);

        PurchaseReturn savedPurchaseReturn = purchaseReturnRepository.save(purchaseReturn);

        // Re-derived from every confirmed return against this purchase, so the
        // purchase and its lines always agree with what has actually gone back.
        recalculateReturnStatus(savedPurchaseReturn.getPurchase());

        return PurchaseReturnMapper.toDto(savedPurchaseReturn);
    }

    /**
     * Cancels a confirmed purchase return, undoing everything confirming it did.
     *
     * <ul>
     *   <li>Stock: every current line's units (quantity + free) go back into the
     *       location the return was raised at, with an IN audit row.</li>
     *   <li>Purchase return status: re-derived; CANCELLED lines no longer count.</li>
     *   <li>Supplier payable / credit: not stored anywhere — the KPIs and reports
     *       sum CONFIRMED returns only, so leaving CONFIRMED is what reverses them.</li>
     * </ul>
     *
     * <p>Only CONFIRMED can be cancelled: a draft moved nothing (it is deleted
     * instead), and a cancelled return has already been reversed.
     */
    @Override
    public PurchaseReturnDto cancelPurchaseReturn(
            Long purchaseReturnId,
            String cancelReason,
            UserDetails user) {

        if (purchaseReturnId == null) {
            throw new RuntimeException("Purchase return id is required");
        }

        if (cancelReason == null || cancelReason.isBlank()) {
            throw new RuntimeException("Cancel reason is required");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(purchaseReturnId)
                .orElseThrow(() -> new RuntimeException(
                        "Purchase return not found: " + purchaseReturnId));

        assertReturnBelongsToLocation(purchaseReturn, location, persistentUser);

        if (purchaseReturn.getStatus() != PurchaseReturnStatus.CONFIRMED) {
            throw new RuntimeException(
                    "Only a confirmed purchase return can be cancelled. This one is "
                            + purchaseReturn.getStatus() + ".");
        }

        LocationType locationType = purchaseReturn.getWarehouseId() != null
                ? LocationType.WAREHOUSE
                : LocationType.PHARMACY;

        String locationId = purchaseReturn.getWarehouseId() != null
                ? purchaseReturn.getWarehouseId()
                : purchaseReturn.getPharmacyId();

        String actor = String.valueOf(persistentUser.getUserId());
        LocalDateTime now = LocalDateTime.now();

        incrementInventoryForCancel(purchaseReturn, locationType, locationId, actor, now);

        purchaseReturn.setStatus(PurchaseReturnStatus.CANCELLED);
        purchaseReturn.setCancelReason(cancelReason.trim());
        purchaseReturn.setModifiedBy(actor);
        purchaseReturn.setModifiedAt(now);

        PurchaseReturn savedPurchaseReturn = purchaseReturnRepository.saveAndFlush(purchaseReturn);

        // Flushed first so the CANCELLED status is visible to the query that
        // re-derives the purchase's return status.
        recalculateReturnStatus(savedPurchaseReturn.getPurchase());

        return PurchaseReturnMapper.toDto(savedPurchaseReturn);
    }

    // Mirror of decrementInventoryForReturn: puts back exactly what confirming
    // (and any later /edit revisions) took out — the current line's units.
    private void incrementInventoryForCancel(
            PurchaseReturn purchaseReturn,
            LocationType locationType,
            String locationId,
            String actor,
            LocalDateTime now) {

        if (purchaseReturn.getPurchaseReturnDetails() == null) {
            return;
        }

        InventoryAdjuster adjuster = adjusters.of(locationType);

        for (PurchaseReturnDetails detail : purchaseReturn.getPurchaseReturnDetails()) {

            if (!detail.isCurrent()) {
                continue;
            }

            BatchDetails batch = detail.getBatch();
            PackagingDetails packaging = batch.getPackagingDetails();

            long stockQty = toStockUnits(packaging, returnedUnits(detail));

            if (stockQty <= 0) {
                continue;
            }

            adjuster.increment(new StockAdjustment(
                    locationId,
                    detail.getProduct(),
                    packaging,
                    batch,
                    stockQty,
                    TransactionType.PURCHASE_RETURN,
                    null,
                    null,
                    actor,
                    now));
        }
    }

    // BigDecimal.equals is scale-sensitive (800 vs 800.00), so compare by value.
    private static boolean sameAmount(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    // Copies a line into its next revision, changing only the two quantities;
    // the caller sets the amounts.
    private PurchaseReturnDetails newRevision(
            PurchaseReturnDetails current,
            Long newQty,
            Long newFreeQty,
            String actor,
            LocalDateTime now) {

        PurchaseReturnDetails revision = new PurchaseReturnDetails();

        revision.setPurchaseReturn(current.getPurchaseReturn());
        revision.setProduct(current.getProduct());
        revision.setBatch(current.getBatch());
        revision.setPurchaseReturnQuantity(newQty);
        revision.setFreeReturnQuantity(newFreeQty);
        revision.setReturnReason(current.getReturnReason());
        revision.setGrossAmount(current.getGrossAmount());
        revision.setGstAmount(current.getGstAmount());
        revision.setNetAmount(current.getNetAmount());
        revision.setRevisionNo(current.currentRevisionNo() + 1);
        revision.setIsActive(true);
        revision.setPreviousDetailId(current.getPurchaseReturnDetailId());
        revision.setCreatedBy(actor);
        revision.setCreatedAt(now);
        revision.setModifiedBy(null);
        revision.setModifiedAt(null);

        return revision;
    }

    // On a confirmed return the old quantity has already left stock, so only the
    // difference moves: returning more takes more out, returning less puts the
    // surplus back.
    private void adjustStockForRevision(
            PurchaseReturnDetails previous,
            PurchaseReturnDetails revision,
            LocationType locationType,
            String locationId,
            String actor,
            LocalDateTime now) {

        BatchDetails batch = revision.getBatch();
        PackagingDetails packaging = batch.getPackagingDetails();

        // Both sides count free units, so revising only the free quantity still
        // moves stock.
        long delta = toStockUnits(packaging, returnedUnits(revision))
                - toStockUnits(packaging, returnedUnits(previous));

        if (delta == 0) {
            return;
        }

        StockAdjustment adjustment = new StockAdjustment(
                locationId,
                revision.getProduct(),
                packaging,
                batch,
                Math.abs(delta),
                TransactionType.PURCHASE_RETURN,
                null,
                null,
                actor,
                now);

        InventoryAdjuster adjuster = adjusters.of(locationType);

        if (delta > 0) {
            adjuster.decrement(adjustment);
        } else {
            adjuster.increment(adjustment);
        }
    }

    // Stock is tracked in smallest units — same conversion used when the
    // purchase originally brought this batch in.
    /**
     * Recomputes how much of a purchase has been returned, on the purchase
     * header and on each of its lines.
     *
     * <p>Derived, never incremented: it re-reads every confirmed, current return
     * line for the purchase and works the answer out from scratch. That is what
     * makes it correct under revision and cancellation — when {@code /edit}
     * revises a confirmed return's quantity downward, a line that had reached
     * FULLY_RETURNED drops back to PARTIALLY_RETURNED on its own, which an
     * incremental counter could not do.
     *
     * <p>Drafts contribute nothing, so this is safe to call after any save.
     */
    private void recalculateReturnStatus(Purchase purchase) {

        if (purchase == null || purchase.getPurchaseDetails() == null) {
            return;
        }

        List<PurchaseReturnDetails> returnedLines =
                purchaseReturnDetailsRepository.findCountableLines(
                        purchase.getPurchaseId(),
                        PurchaseReturnStatus.CONFIRMED);

        // Returns point at a product and a batch, not at a purchase line, so the
        // two sides are matched on that pair.
        Map<String, long[]> returnedByLine = new HashMap<>();

        for (PurchaseReturnDetails line : returnedLines) {

            String key = lineKey(
                    line.getProduct() != null ? line.getProduct().getProductId() : null,
                    line.getBatch() != null ? line.getBatch().getBatchId() : null);

            long[] totals = returnedByLine.computeIfAbsent(key, k -> new long[2]);

            totals[0] += line.getPurchaseReturnQuantity() != null
                    ? line.getPurchaseReturnQuantity()
                    : 0L;

            totals[1] += line.getFreeReturnQuantity() != null
                    ? line.getFreeReturnQuantity()
                    : 0L;
        }

        boolean allFully = true;
        boolean allNot = true;

        for (PurchaseDetails detail : purchase.getPurchaseDetails()) {

            String key = lineKey(
                    detail.getProduct() != null ? detail.getProduct().getProductId() : null,
                    detail.getBatch() != null ? detail.getBatch().getBatchId() : null);

            long[] returned = returnedByLine.getOrDefault(key, new long[2]);

            ReturnStatus status = lineReturnStatus(
                    returned[0],
                    returned[1],
                    detail.getPurchaseQuantity() != null ? detail.getPurchaseQuantity() : 0L,
                    detail.getFreeQuantity() != null ? detail.getFreeQuantity() : 0L);

            detail.setReturnDetailsStatus(status);

            if (status != ReturnStatus.FULLY_RETURNED) {
                allFully = false;
            }

            if (status != ReturnStatus.NOT_RETURNED) {
                allNot = false;
            }
        }

        // The header is the roll-up of its lines: untouched only while every line
        // is, complete only once every line is.
        ReturnStatus headerStatus;

        if (purchase.getPurchaseDetails().isEmpty() || allNot) {
            headerStatus = ReturnStatus.NOT_RETURNED;
        } else if (allFully) {
            headerStatus = ReturnStatus.FULLY_RETURNED;
        } else {
            headerStatus = ReturnStatus.PARTIALLY_RETURNED;
        }

        purchase.setReturnStatus(headerStatus);

        purchaseRepository.save(purchase);
    }

    /**
     * Status of one purchase line.
     *
     * <p>Quantity and free units are judged separately and both must be settled
     * before a line counts as fully returned: 50 bought with 10 free is only
     * complete when all 60 have gone back, not when the 50 have.
     */
    private ReturnStatus lineReturnStatus(
            long returnedQty,
            long returnedFree,
            long purchasedQty,
            long purchasedFree) {

        if (returnedQty <= 0 && returnedFree <= 0) {
            return ReturnStatus.NOT_RETURNED;
        }

        if (returnedQty >= purchasedQty && returnedFree >= purchasedFree) {
            return ReturnStatus.FULLY_RETURNED;
        }

        return ReturnStatus.PARTIALLY_RETURNED;
    }

    /**
     * Sets each current return line's discountAmount to its share of the
     * purchase discount, and the header's totalDiscountAmount to their sum.
     *
     * <p>The purchase line's discount covers all of its purchaseQuantity, so a
     * return of n units takes discount × n / purchaseQuantity. Free units were
     * never paid for and carry no discount. Lines are matched on product and
     * batch, as in {@link #recalculateReturnStatus}; if a purchase has the same
     * product/batch on more than one line, their discounts and quantities are
     * pooled. Superseded revisions keep the discount they were saved with.
     */
    private void applyPurchaseDiscounts(PurchaseReturn purchaseReturn) {

        Purchase purchase = purchaseReturn.getPurchase();

        // [0] = discount, [1] = purchase quantity, per product/batch
        Map<String, BigDecimal[]> discountByLine = new HashMap<>();

        if (purchase != null && purchase.getPurchaseDetails() != null) {

            for (PurchaseDetails detail : purchase.getPurchaseDetails()) {

                String key = lineKey(
                        detail.getProduct() != null ? detail.getProduct().getProductId() : null,
                        detail.getBatch() != null ? detail.getBatch().getBatchId() : null);

                BigDecimal[] totals = discountByLine.computeIfAbsent(
                        key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});

                if (detail.getDiscount() != null) {
                    totals[0] = totals[0].add(detail.getDiscount());
                }

                if (detail.getPurchaseQuantity() != null) {
                    totals[1] = totals[1].add(BigDecimal.valueOf(detail.getPurchaseQuantity()));
                }
            }
        }

        BigDecimal totalDiscount = BigDecimal.ZERO;

        for (PurchaseReturnDetails line : purchaseReturn.getPurchaseReturnDetails()) {

            if (!line.isCurrent()) {
                continue;
            }

            String key = lineKey(
                    line.getProduct() != null ? line.getProduct().getProductId() : null,
                    line.getBatch() != null ? line.getBatch().getBatchId() : null);

            BigDecimal[] purchased = discountByLine.get(key);

            BigDecimal discount = BigDecimal.ZERO;

            if (purchased != null
                    && purchased[1].signum() > 0
                    && line.getPurchaseReturnQuantity() != null) {

                discount = purchased[0]
                        .multiply(BigDecimal.valueOf(line.getPurchaseReturnQuantity()))
                        .divide(purchased[1], 2, RoundingMode.HALF_UP);
            }

            line.setDiscountAmount(discount);
            totalDiscount = totalDiscount.add(discount);
        }

        purchaseReturn.setTotalDiscountAmount(totalDiscount);
    }

    private String lineKey(String productId, String batchId) {
        return productId + "|" + batchId;
    }

    /**
     * Units leaving stock for one return line: the returned quantity plus the
     * free units going back with it.
     *
     * <p>Free goods were brought IN by the purchase — PurchaseServiceImpl stocks
     * {@code (purchaseQty + freeQty)} — so a return that left them out would take
     * less off the books than the purchase put on, and inventory would drift
     * upward with every return that included free goods.
     */
    private long returnedUnits(PurchaseReturnDetails detail) {

        long qty = detail.getPurchaseReturnQuantity() != null
                ? detail.getPurchaseReturnQuantity()
                : 0L;

        long freeQty = detail.getFreeReturnQuantity() != null
                ? detail.getFreeReturnQuantity()
                : 0L;

        return qty + freeQty;
    }

    private long toStockUnits(PackagingDetails packaging, Long purchaseQty) {

        long qty = purchaseQty != null ? purchaseQty : 0L;

        long purchaseUnitContains = (packaging != null && packaging.getPurchaseUnitContains() != null)
                ? packaging.getPurchaseUnitContains()
                : 1L;

        return qty * purchaseUnitContains;
    }

    // A return created with no status is a draft: the safe reading of an absent
    // value is "not yet committed", never "move the stock".
    private PurchaseReturnStatus resolveCreateStatus(PurchaseReturnStatus requested) {

        if (requested == null) {
            return PurchaseReturnStatus.DRAFT;
        }

        if (requested == PurchaseReturnStatus.CANCELLED) {
            throw new RuntimeException("A purchase return cannot be created as CANCELLED.");
        }

        return requested;
    }

    // Throws unless the return was raised at the caller's current location.
    private void assertReturnBelongsToLocation(
            PurchaseReturn purchaseReturn,
            LocationContext location,
            UserDetails persistentUser) {

        if (location.isWarehouse()) {

            if (!location.getLocationId().equals(purchaseReturn.getWarehouseId())) {
                throw new RuntimeException("This purchase return does not belong to your warehouse.");
            }

            return;
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        if (!pharmacyId.equals(purchaseReturn.getPharmacyId())) {
            throw new RuntimeException("This purchase return does not belong to your pharmacy.");
        }
    }

    // Swaps a draft's lines for the ones in the payload. orphanRemoval on the
    // association deletes the replaced rows, so the draft always matches what was
    // last sent rather than accumulating lines across edits.
    private void replaceReturnDetails(
            PurchaseReturn purchaseReturn,
            PurchaseReturnDto purchaseReturnDto,
            String actor,
            LocalDateTime now) {

        purchaseReturn.getPurchaseReturnDetails().clear();

        if (purchaseReturnDto.getPurchaseReturnDetails() == null) {
            return;
        }

        for (var detailsDto : purchaseReturnDto.getPurchaseReturnDetails()) {

            PurchaseReturnDetails detail = PurchaseReturnDetailsMapper.toEntity(detailsDto);

            detail.setPurchaseReturn(purchaseReturn);
            detail.setCreatedBy(actor);
            detail.setCreatedAt(now);
            detail.setModifiedBy(null);
            detail.setModifiedAt(null);

            purchaseReturn.getPurchaseReturnDetails().add(detail);
        }

        // Same index-aligned product/batch resolution the create path uses.
        resolveReturnDetails(purchaseReturn, purchaseReturnDto);
    }

    // Resolves the managed product/batch for each return line, matching the
    // pattern PurchaseServiceImpl uses when a purchase line is created.
    private void resolveReturnDetails(PurchaseReturn purchaseReturn, PurchaseReturnDto purchaseReturnDto) {

        if (purchaseReturn.getPurchaseReturnDetails() == null) {
            return;
        }

        for (int i = 0; i < purchaseReturn.getPurchaseReturnDetails().size(); i++) {

            PurchaseReturnDetails detail = purchaseReturn.getPurchaseReturnDetails().get(i);
            var dto = purchaseReturnDto.getPurchaseReturnDetails().get(i);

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
        }
    }

    // A purchase return sends stock back to the supplier — an OUT movement against
    // whichever location (pharmacy/warehouse) the return was raised at. Reuses the
    // same InventoryAdjuster the purchase flow uses to bring stock IN, so the
    // sufficiency check and pharma_inventory_audit / pharma_warehouse_inventory_audit
    // row are written the same way, just tagged PURCHASE_RETURN / OUT.
    private void decrementInventoryForReturn(
            PurchaseReturn purchaseReturn,
            LocationType locationType,
            String locationId,
            String actor,
            LocalDateTime now) {

        if (purchaseReturn.getPurchaseReturnDetails() == null) {
            return;
        }

        InventoryAdjuster adjuster = adjusters.of(locationType);

        for (PurchaseReturnDetails detail : purchaseReturn.getPurchaseReturnDetails()) {

            // Superseded revisions are history, not stock to move.
            if (!detail.isCurrent()) {
                continue;
            }

            BatchDetails batch = detail.getBatch();
            PackagingDetails packaging = batch.getPackagingDetails();

            long stockQty = toStockUnits(packaging, returnedUnits(detail));

            adjuster.decrement(new StockAdjustment(
                    locationId,
                    detail.getProduct(),
                    packaging,
                    batch,
                    stockQty,
                    TransactionType.PURCHASE_RETURN,
                    null,   // no distribution line for a purchase return
                    null,   // no purchase line to trace back to — this is a return, not a purchase
                    actor,
                    now));
        }
    }

    private String generateReturnNo(String pharmacyId) {

        int year = LocalDate.now().getYear();
        String prefix = "PR-" + year + "-";

        List<String> latest = purchaseReturnRepository.findLatestReturnNo(
                prefix,
                pharmacyId,
                PageRequest.of(0, 1)
        );

        int nextNumber = 1;

        if (!latest.isEmpty()) {

            String latestReturnNo = latest.get(0);

            String numberPart = latestReturnNo.substring(prefix.length());

            nextNumber = Integer.parseInt(numberPart) + 1;
        }

        return prefix + String.format("%05d", nextNumber);
    }

    private String generateReturnNoForWarehouse(String warehouseId) {

        int year = LocalDate.now().getYear();
        String prefix = "PR-" + year + "-";

        List<String> latest = purchaseReturnRepository.findLatestReturnNoByWarehouse(
                prefix,
                warehouseId,
                PageRequest.of(0, 1)
        );

        int nextNumber = 1;

        if (!latest.isEmpty()) {

            String latestReturnNo = latest.get(0);

            String numberPart = latestReturnNo.substring(prefix.length());

            nextNumber = Integer.parseInt(numberPart) + 1;
        }

        return prefix + String.format("%05d", nextNumber);
    }

    private void stampAuditFields(PurchaseReturn purchaseReturn, String actor, LocalDateTime now) {

        purchaseReturn.setPurchaseReturnDate(now);
        purchaseReturn.setCreatedBy(actor);
        purchaseReturn.setCreatedAt(now);
        purchaseReturn.setModifiedBy(null);
        purchaseReturn.setModifiedAt(null);

        if (purchaseReturn.getPurchaseReturnDetails() != null) {

            for (PurchaseReturnDetails detail : purchaseReturn.getPurchaseReturnDetails()) {

                detail.setPurchaseReturn(purchaseReturn);
                detail.setCreatedBy(actor);
                detail.setCreatedAt(now);
                detail.setModifiedBy(null);
                detail.setModifiedAt(null);
            }
        }
    }
}
