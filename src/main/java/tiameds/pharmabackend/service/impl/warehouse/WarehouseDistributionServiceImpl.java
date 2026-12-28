package tiameds.pharmabackend.service.impl.warehouse;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tiameds.pharmabackend.context.LocationContext;
import tiameds.pharmabackend.context.LocationContextResolver;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.warehouse.*;
import tiameds.pharmabackend.entity.PharmacyDetails;
import tiameds.pharmabackend.entity.PharmacyOrganization;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.entity.product.BatchDetails;
import tiameds.pharmabackend.entity.purchase.Purchase;
import tiameds.pharmabackend.entity.purchase.PurchaseDetails;
import tiameds.pharmabackend.entity.warehouse.StockIndentDetails;
import tiameds.pharmabackend.entity.warehouse.WarehouseInventory;
import tiameds.pharmabackend.entity.warehouse.StockIndent;
import tiameds.pharmabackend.entity.product.PackagingDetails;
import tiameds.pharmabackend.entity.product.ProductDetails;
import tiameds.pharmabackend.entity.warehouse.Warehouse;
import tiameds.pharmabackend.entity.warehouse.WarehouseDistribution;
import tiameds.pharmabackend.entity.warehouse.WarehouseDistributionDetails;
import tiameds.pharmabackend.entity.warehouse.WarehouseDistributionStatus;
import tiameds.pharmabackend.enums.DamagedReturnStatus;
import tiameds.pharmabackend.enums.DistributionStatus;
import tiameds.pharmabackend.enums.LocationType;
import tiameds.pharmabackend.exception.ResourceNotFoundException;
import tiameds.pharmabackend.repository.PharmacyDetailsRepository;
import tiameds.pharmabackend.repository.product.BatchDetailsRepository;
import tiameds.pharmabackend.repository.product.PackagingDetailsRepository;
import tiameds.pharmabackend.repository.product.ProductDetailsRepository;
import tiameds.pharmabackend.repository.purchase.PurchaseDetailsRepository;
import tiameds.pharmabackend.repository.purchase.PurchaseRepository;
import tiameds.pharmabackend.repository.warehouse.StockIndentRepository;
import tiameds.pharmabackend.repository.warehouse.WarehouseDistributionDetailsRepository;
import tiameds.pharmabackend.repository.warehouse.WarehouseDistributionRepository;
import tiameds.pharmabackend.repository.warehouse.WarehouseDistributionStatusRepository;
import tiameds.pharmabackend.repository.warehouse.WarehouseInventoryRepository;
import tiameds.pharmabackend.repository.warehouse.WarehouseRepository;
import tiameds.pharmabackend.repository.support.FuzzySearch;
import tiameds.pharmabackend.service.PharmacyOrganizationService;
import tiameds.pharmabackend.service.warehouse.StockIndentService;
import tiameds.pharmabackend.service.impl.warehouse.stock.InventoryAdjusters;
import tiameds.pharmabackend.service.warehouse.WarehouseDistributionService;
import tiameds.pharmabackend.service.warehouse.stock.InventoryAdjuster;
import tiameds.pharmabackend.service.warehouse.stock.StockAdjustment;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class WarehouseDistributionServiceImpl implements WarehouseDistributionService {

    private final WarehouseDistributionRepository distributionRepository;
    private final WarehouseDistributionDetailsRepository detailsRepository;
    private final WarehouseDistributionStatusRepository statusRepository;
    private final ProductDetailsRepository productRepository;
    private final PackagingDetailsRepository packagingRepository;
    private final BatchDetailsRepository batchRepository;
    private final AllocationNoGenerator allocationNoGenerator;
    private final InventoryAdjusters adjusters;
    private final WarehouseRepository warehouseRepository;
    private final PharmacyDetailsRepository pharmacyRepository;
    private final PharmacyOrganizationService organizationService;
    private final LocationContextResolver locationContextResolver;
    private final StockIndentRepository stockIndentRepository;
    private final PurchaseRepository purchaseRepository;
    private final PurchaseDetailsRepository purchaseDetailsRepository;
    private final WarehouseInventoryRepository warehouseInventoryRepository;
    private final StockIndentService stockIndentService;

    // Stock Indent statuses (StockIndent.stockIndentStatus is a plain string).
    private static final String STOCK_INDENT_COMPLETED = "COMPLETED";
    private static final String STOCK_INDENT_PARTIALLY_ALLOCATED = "PARTIALLY_ALLOCATED";
    private static final String STOCK_INDENT_CLOSED = "CLOSED";

    @Override
    public WarehouseDistributionResponse createAllocation(WarehouseDistributionRequest request, UserDetails user) {
        String actor = actorOf(user);
        LocalDateTime now = LocalDateTime.now();

        if (request.getLines() == null || request.getLines().isEmpty()) {
            throw new IllegalArgumentException("At least one allocation line is required");
        }

        validateAllocation(request, user);

        // The allocation number is sequenced per organization, so resolve the acting
        // user's organization before generating it.
        Long organizationId = organizationService.getUserOrganization(user.getUserId())
                .getOrganizationId();

        WarehouseDistribution dist = new WarehouseDistribution();
        // Stamp the owning organization so the allocation number is sequenced within
        // it and the composite (organization_id, allocation_no) uniqueness holds.
        dist.setOrganizationId(organizationId);
        dist.setAllocationMode(request.getAllocationMode());
        // Server-assigned: any client-supplied allocationNo is ignored so the number
        // is authoritative and unique (within the organization).
        dist.setAllocationNo(allocationNoGenerator.generate(organizationId));
        dist.setAllocationDate(now);
        dist.setDistributionType(request.getDistributionType());
        dist.setReference(request.getReference());
        dist.setRemarks(request.getRemarks());
        dist.setStockIndentId(request.getStockIndentId());
        // With a linked indent, the invoice number is taken from the purchase that
        // fulfilled it rather than trusted from the request.
        if (request.getStockIndentId() != null) {
            dist.setPurchaseInvoiceNo(purchaseRepository.findByStockIndentId(request.getStockIndentId())
                    .map(Purchase::getInvoiceNo)
                    .orElse(null));
        } else {
            dist.setPurchaseInvoiceNo(
                    request.getPurchaseInvoiceNo() == null || request.getPurchaseInvoiceNo().isBlank()
                            ? null : request.getPurchaseInvoiceNo().trim());
        }
        dist.setSourceType(request.getSourceType());
        dist.setSourceId(request.getSourceId());
        dist.setDestinationType(request.getDestinationType());
        dist.setDestinationId(request.getDestinationId());
        // The requesting warehouse is the one the acting user is operating as for this
        // request (X-Warehouse-Id, or their only warehouse), not a client input. Stamp
        // it whenever the acting location resolves to a WAREHOUSE — this covers a
        // WAREHOUSE MANAGER as well as a SUPER ADMIN operating on a warehouse; a
        // pharmacy context leaves it null.
        //
        // Without this, super-admin-created allocations had a null allocationRequestedBy
        // and so never appeared in /warehouse/distribution/warehouse/list (outgoing
        // branch) nor in /warehouse/distribution/warehouse/requested-by/kpi — both key
        // on allocationRequestedBy.
        //
        // OLD: only a warehouse manager was stamped, so super-admin allocations were lost.
        // dist.setAllocationRequestedBy(
        //         locationContextResolver.isWarehouseManager(user)
        //                 ? locationContextResolver.resolve(user).getLocationId()
        //                 : null);
        String allocationRequestedBy = null;
        if (locationContextResolver.isWarehouseManager(user)
                || locationContextResolver.isSuperAdmin(user)) {
            LocationContext actingLocation = locationContextResolver.resolve(user);
            if (actingLocation.getType() == LocationType.WAREHOUSE) {
                allocationRequestedBy = actingLocation.getLocationId();
            }
        }
        dist.setAllocationRequestedBy(allocationRequestedBy);
        dist.setCreatedBy(actor);
        dist.setCreatedAt(now);
        WarehouseDistribution saved = distributionRepository.save(dist);

        for (WarehouseDistributionLineRequest lr : request.getLines()) {
            WarehouseDistributionDetails line = new WarehouseDistributionDetails();
            line.setWarehouseDistribution(saved);
            line.setProduct(productRepository.getReferenceById(lr.getProductId()));
            line.setPackaging(packagingRepository.getReferenceById(lr.getPackagingId()));
            line.setBatch(batchRepository.getReferenceById(lr.getBatchId()));
            line.setIssueQuantity(lr.getIssueQuantity());
            line.setStockReturnStatus(DamagedReturnStatus.NOT_RETURNED);
            line.setCreatedBy(actor);
            line.setCreatedAt(now);
            detailsRepository.save(line);
        }

        appendStatus(saved, DistributionStatus.DISTRIBUTION_CREATED, actor, now);
        if (saved.getStockIndentId() != null) {
            updateStockIndentAllocationStatus(saved.getStockIndentId(), now);
        }
        log.info("Created distribution {} ({} {} -> {} {}) with {} line(s)",
                saved.getWarehouseDistributionId(), saved.getSourceType(), saved.getSourceId(),
                saved.getDestinationType(), saved.getDestinationId(), request.getLines().size());
        return getById(saved.getWarehouseDistributionId());
    }

    @Override
    public void dispatch(Long distributionId, WarehouseDistributionDispatchRequest request, UserDetails user) {
        String actor = actorOf(user);
        LocalDateTime now = LocalDateTime.now();
        WarehouseDistribution dist = getOrThrow(distributionId);

        // Guard: only a freshly created allocation may be dispatched — prevents
        // dispatching twice (which would deduct source stock twice).
        requireStatus(distributionId, DistributionStatus.DISTRIBUTION_CREATED, "dispatch");

        // Per-line sender payloads keyed by the allocation line id. A line that is
        // omitted from the request defaults to its issued quantity (full dispatch)
        // with no remark.
        Map<Long, WarehouseDistributionDispatchLineRequest> dispatchByLine = dispatchLinesById(request);

        List<WarehouseDistributionDetails> lines = linesOf(distributionId);
        InventoryAdjuster source = adjusters.of(dist.getSourceType());
        for (WarehouseDistributionDetails line : lines) {
            WarehouseDistributionDispatchLineRequest lr =
                    dispatchByLine.get(line.getWarehouseDistributionDetailsId());
            long dispatched = (lr != null && lr.getDispatchedQuantity() != null)
                    ? lr.getDispatchedQuantity() : line.getIssueQuantity();

            // A short dispatch is allowed, but you can never dispatch more than what
            // was allocated.
            if (dispatched > line.getIssueQuantity()) {
                throw new IllegalArgumentException(
                        "Dispatched quantity (" + dispatched + ") cannot exceed the issued quantity ("
                                + line.getIssueQuantity() + ") for line "
                                + line.getWarehouseDistributionDetailsId());
            }

            // Persist the actual shipped quantity and the sender's remark so they
            // surface in the response and bound what the destination may receive.
            line.setDispatchedQuantity(dispatched);
            if (lr != null) {
                line.setDispatchRemarks(lr.getRemarks());
            }
            line.setModifiedBy(actor);
            line.setModifiedAt(now);
            detailsRepository.save(line);

            source.decrement(new StockAdjustment(
                    dist.getSourceId(), line.getProduct(), line.getPackaging(), line.getBatch(),
                    dispatched, line, actor, now));
        }

        // Reject line ids in the request that don't belong to this distribution.
        dispatchByLine.keySet().removeIf(id ->
                lines.stream().anyMatch(l -> l.getWarehouseDistributionDetailsId().equals(id)));
        if (!dispatchByLine.isEmpty()) {
            throw new IllegalArgumentException(
                    "Dispatched lines do not belong to distribution " + distributionId + ": "
                            + dispatchByLine.keySet());
        }

        appendStatus(dist, DistributionStatus.PRODUCTS_DISPATCHED, actor, now);
    }

    /**
     * Builds a map of allocation-line id -> the sender's dispatch payload (dispatched
     * quantity and remark), validating that each referenced line carries an id and a
     * non-negative quantity.
     */
    private Map<Long, WarehouseDistributionDispatchLineRequest> dispatchLinesById(
            WarehouseDistributionDispatchRequest request) {
        Map<Long, WarehouseDistributionDispatchLineRequest> byLine = new HashMap<>();
        if (request == null || request.getLines() == null || request.getLines().isEmpty()) {
            return byLine;
        }
        for (WarehouseDistributionDispatchLineRequest lr : request.getLines()) {
            if (lr.getWarehouseDistributionDetailsId() == null) {
                throw new IllegalArgumentException(
                        "warehouseDistributionDetailsId is required for every dispatched line");
            }
            if (lr.getDispatchedQuantity() == null || lr.getDispatchedQuantity() < 0) {
                throw new IllegalArgumentException("Dispatched quantity must be zero or positive");
            }
            byLine.put(lr.getWarehouseDistributionDetailsId(), lr);
        }
        return byLine;
    }

    @Override
    public void receive(Long distributionId, WarehouseDistributionReceiveRequest request, UserDetails user) {
        String actor = actorOf(user);
        LocalDateTime now = LocalDateTime.now();
        WarehouseDistribution dist = getOrThrow(distributionId);

        // Guard: only dispatched stock may be received — prevents receiving before
        // dispatch and receiving twice.
        requireStatus(distributionId, DistributionStatus.PRODUCTS_DISPATCHED, "receive");

        // Per-line receiver payloads keyed by the dispatched line id. A line that is
        // omitted from the request defaults to its issued quantity, zero damaged and
        // no remarks.
        Map<Long, WarehouseDistributionReceiveLineRequest> receiveByLine = receiveLinesById(request);

        List<WarehouseDistributionDetails> lines = linesOf(distributionId);
        InventoryAdjuster destination = adjusters.of(dist.getDestinationType());
        for (WarehouseDistributionDetails line : lines) {
            WarehouseDistributionReceiveLineRequest lr =
                    receiveByLine.get(line.getWarehouseDistributionDetailsId());
            // Receipt is bounded by what was actually dispatched, not what was issued
            // (the sender may have shipped short). Fall back to the issued quantity for
            // any line dispatched before dispatchedQuantity was tracked.
            long dispatched = line.getDispatchedQuantity() != null
                    ? line.getDispatchedQuantity() : line.getIssueQuantity();
            long received = (lr != null && lr.getReceivedQuantity() != null)
                    ? lr.getReceivedQuantity() : dispatched;
            long damaged = (lr != null && lr.getDamagedQuantity() != null)
                    ? lr.getDamagedQuantity() : 0L;

            // A partial receipt is allowed, but you can never receive more than what
            // was dispatched.
            if (received > dispatched) {
                throw new IllegalArgumentException(
                        "Received quantity (" + received + ") cannot exceed the dispatched quantity ("
                                + dispatched + ") for line "
                                + line.getWarehouseDistributionDetailsId());
            }

            // Received plus damaged/not-received can account for at most the dispatched
            // quantity — anything beyond that is inconsistent.
            if (received + damaged > dispatched) {
                throw new IllegalArgumentException(
                        "Received (" + received + ") plus damaged/not-received (" + damaged
                                + ") cannot exceed the dispatched quantity (" + dispatched
                                + ") for line " + line.getWarehouseDistributionDetailsId());
            }

            // Persist the actual arrived quantity, the damaged/not-received quantity
            // and the receiver's remarks so they surface in the response and are
            // available for later reconciliation.
            line.setReceivedQuantity(received);
            line.setDamagedQuantity(damaged);
            if (lr != null) {
                line.setReceiveRemarks(lr.getRemarks());
            }
            line.setModifiedBy(actor);
            line.setModifiedAt(now);
            detailsRepository.save(line);

            destination.increment(new StockAdjustment(
                    dist.getDestinationId(), line.getProduct(), line.getPackaging(), line.getBatch(),
                    received, line, actor, now));
        }

        // Reject line ids in the request that don't belong to this distribution.
        receiveByLine.keySet().removeIf(id ->
                lines.stream().anyMatch(l -> l.getWarehouseDistributionDetailsId().equals(id)));
        if (!receiveByLine.isEmpty()) {
            throw new IllegalArgumentException(
                    "Received lines do not belong to distribution " + distributionId + ": "
                            + receiveByLine.keySet());
        }

        appendStatus(dist, DistributionStatus.STOCK_RECEIVED, actor, now);
    }

    /**
     * Builds a map of dispatched-line id -> the receiver's line payload (received
     * quantity, damaged/not-received quantity and remarks), validating that each
     * referenced line carries an id and non-negative quantities.
     */
    private Map<Long, WarehouseDistributionReceiveLineRequest> receiveLinesById(
            WarehouseDistributionReceiveRequest request) {
        Map<Long, WarehouseDistributionReceiveLineRequest> byLine = new HashMap<>();
        if (request == null || request.getLines() == null || request.getLines().isEmpty()) {
            return byLine;
        }
        for (WarehouseDistributionReceiveLineRequest lr : request.getLines()) {
            if (lr.getWarehouseDistributionDetailsId() == null) {
                throw new IllegalArgumentException(
                        "warehouseDistributionDetailsId is required for every received line");
            }
            if (lr.getReceivedQuantity() == null || lr.getReceivedQuantity() < 0) {
                throw new IllegalArgumentException("Received quantity must be zero or positive");
            }
            if (lr.getDamagedQuantity() != null && lr.getDamagedQuantity() < 0) {
                throw new IllegalArgumentException("Damaged/not-received quantity must be zero or positive");
            }
            byLine.put(lr.getWarehouseDistributionDetailsId(), lr);
        }
        return byLine;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WarehouseDistributionResponse> getByStockIndentId(Long stockIndentId, UserDetails user) {
        // Throws unless the caller may open this indent (its warehouse, or the
        // pharmacy that raised it) — the allocations are shown on that same screen.
        stockIndentService.getStockIndentById(stockIndentId, user);
        return distributionRepository.findByStockIndentIdOrderByWarehouseDistributionIdDesc(stockIndentId)
                .stream()
                .map(dist -> getById(dist.getWarehouseDistributionId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseDistributionResponse getById(Long distributionId) {
        WarehouseDistribution dist = getOrThrow(distributionId);
        // Lines with product/packaging/batch fetched in one query (a JOIN FETCH, so no
        // N+1 on the nested associations).
        List<WarehouseDistributionDetails> lines =
                detailsRepository.findLinesWithProductGraph(distributionId);
        // Status history comes from the @OneToMany (ordered oldest-first by @OrderBy);
        // the current status is simply the last entry, so no separate query is needed.
        List<WarehouseDistributionStatus> statusHistory = dist.getStatuses();
        DistributionStatus currentStatus = statusHistory.isEmpty()
                ? null
                : statusHistory.getLast().getWarehouseDistributionStatus();
        return toResponse(dist, lines, statusHistory, currentStatus);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WarehouseDistributionSummaryResponse> getAll(
            UserDetails user, int page, int size, WarehouseDistributionListFilter filter) {
        String warehouseId = actingWarehouseId(user);
        WarehouseDistributionListFilter f =
                filter != null ? filter : new WarehouseDistributionListFilter();

        // Outgoing (requested by this warehouse) + incoming (this warehouse is the
        // destination) — the same scope as before, one page at a time.
        return distributionPage(
                forWarehouseScope(warehouseId),
                warehouseId,
                page, size, f.getSearch(), f.getStatus(), f.getFromDate(), f.getToDate(),
                blankToNull(f.getSourceId()), blankToNull(f.getDestinationId()));
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseDistributionFilterOptionsDto getListFilterOptions(UserDetails user) {
        String warehouseId = actingWarehouseId(user);

        List<Object[]> sources = distributionRepository.findSourceStoresForWarehouse(
                warehouseId, LocationType.WAREHOUSE);
        List<Object[]> destinations = distributionRepository.findDestinationStoresForWarehouse(
                warehouseId, LocationType.WAREHOUSE);

        // Every referenced store's name, in one warehouse and one pharmacy lookup.
        Set<String> warehouseIds = new HashSet<>();
        Set<String> pharmacyIds = new HashSet<>();
        for (Object[] row : sources) {
            collectStoreId((LocationType) row[0], (String) row[1], warehouseIds, pharmacyIds);
        }
        for (Object[] row : destinations) {
            collectStoreId((LocationType) row[0], (String) row[1], warehouseIds, pharmacyIds);
        }
        Map<String, String> warehouseNames = warehouseRepository.findAllById(warehouseIds).stream()
                .collect(Collectors.toMap(Warehouse::getWarehouseId, Warehouse::getWarehouseName));
        Map<String, String> pharmacyNames = pharmacyRepository.findAllById(pharmacyIds).stream()
                .collect(Collectors.toMap(PharmacyDetails::getPharmacyId, PharmacyDetails::getPharmacyName));

        return new WarehouseDistributionFilterOptionsDto(
                toStoreOptions(sources, warehouseNames, pharmacyNames),
                toStoreOptions(destinations, warehouseNames, pharmacyNames));
    }

    // [type, id] rows -> store options sorted by name (id when the name is
    // missing), case-insensitive. Rows without an id are skipped.
    private List<WarehouseDistributionFilterOptionsDto.StoreOption> toStoreOptions(
            List<Object[]> rows, Map<String, String> warehouseNames, Map<String, String> pharmacyNames) {
        return rows.stream()
                .filter(row -> row[1] != null)
                .map(row -> {
                    LocationType type = (LocationType) row[0];
                    String id = (String) row[1];
                    return new WarehouseDistributionFilterOptionsDto.StoreOption(
                            type, id, storeName(type, id, warehouseNames, pharmacyNames));
                })
                .sorted(Comparator.comparing(
                        (WarehouseDistributionFilterOptionsDto.StoreOption o) ->
                                o.name() != null ? o.name() : o.id(),
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // Distributions the warehouse is involved in: requested by it (OUTGOING) or
    // shipped to it as a warehouse (INCOMING). Same rule as the old findForWarehouse.
    private static Specification<WarehouseDistribution> forWarehouseScope(String warehouseId) {
        return (root, query, cb) -> cb.or(
                cb.equal(root.get("allocationRequestedBy"), warehouseId),
                cb.and(
                        cb.equal(root.get("destinationType"), LocationType.WAREHOUSE),
                        cb.equal(root.get("destinationId"), warehouseId)));
    }

    // Distributions with the location at the end named by typeField / idField
    // (sourceType / sourceId or destinationType / destinationId).
    private static Specification<WarehouseDistribution> locationEndScope(
            String typeField, String idField, LocationType type, String locationId) {
        return (root, query, cb) -> cb.and(
                cb.equal(root.get(typeField), type),
                cb.equal(root.get(idField), locationId));
    }

    // Trimmed value, or null when missing, blank or "All".
    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String key = FuzzySearch.normalize(value);
        return key.equals("all") || key.equals("allstores") ? null : value.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WarehouseDistributionSummaryResponse> getBySource(
            UserDetails user, int page, int size, String search, String status,
            LocalDate fromDate, LocalDate toDate) {
        // The acting location may be a warehouse OR a pharmacy, so use the resolved
        // location type rather than assuming WAREHOUSE.
        LocationContext ctx = locationContextResolver.resolve(user);

        // Only distributions shipped FROM this location (it is the source), one page
        // at a time. The id tiebreaker keeps paging stable when two allocations share
        // a timestamp.
        return distributionPage(
                locationEndScope("sourceType", "sourceId", ctx.getType(), ctx.getLocationId()),
                ctx.getLocationId(),
                page, size, search, status, fromDate, toDate, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WarehouseDistributionSummaryResponse> getByDestination(
            UserDetails user, int page, int size, String search, String status,
            LocalDate fromDate, LocalDate toDate) {
        // The acting location may be a warehouse OR a pharmacy, so use the resolved
        // location type rather than assuming WAREHOUSE.
        LocationContext ctx = locationContextResolver.resolve(user);

        // Only distributions shipped TO this location (it is the destination).
        return distributionPage(
                locationEndScope("destinationType", "destinationId", ctx.getType(), ctx.getLocationId()),
                ctx.getLocationId(),
                page, size, search, status, fromDate, toDate, null, null);
    }

    // One page of the distributions matched by scope (one end of the acting
    // location, or the warehouse list's outgoing + incoming rule), newest first.
    // locationId decides each row's INCOMING / OUTGOING direction. The id
    // tiebreaker keeps paging stable when two allocations share a timestamp.
    private PageResponse<WarehouseDistributionSummaryResponse> distributionPage(
            Specification<WarehouseDistribution> scope, String locationId,
            int page, int size, String search, String status,
            LocalDate fromDate, LocalDate toDate,
            String sourceId, String destinationId) {

        Page<WarehouseDistribution> distPage = distributionRepository.findAll(
                distributionListSpec(
                        scope,
                        FuzzySearch.normalize(search),
                        parseStatusFilter(status),
                        fromDate,
                        toDate,
                        sourceId,
                        destinationId),
                PageResponse.request(page, size, Sort.by(
                        Sort.Order.desc("allocationDate"),
                        Sort.Order.desc("warehouseDistributionId"))));

        // Totals, latest status and store names are fetched in bulk for this page only.
        return PageResponse.of(distPage, toSummaries(distPage.getContent(), locationId));
    }

    /**
     * "All" / blank -> no filter. Otherwise the enum constant or the screen label,
     * ignoring case, spaces and punctuation: "Ready to Dispatch" = DISTRIBUTION_CREATED,
     * "Pending Receipt" = PRODUCTS_DISPATCHED, "Completed" = STOCK_RECEIVED,
     * "Rejected" = STOCK_REJECTED.
     */
    private static DistributionStatus parseStatusFilter(String status) {
        String key = FuzzySearch.normalize(status);
        if (key.isEmpty() || key.equals("all") || key.equals("allstatus")) {
            return null;
        }
        return switch (key) {
            case "distributioncreated", "readytodispatch" -> DistributionStatus.DISTRIBUTION_CREATED;
            case "productsdispatched", "pendingreceipt" -> DistributionStatus.PRODUCTS_DISPATCHED;
            case "stockreceived", "completed", "complete" -> DistributionStatus.STOCK_RECEIVED;
            case "stockrejected", "rejected" -> DistributionStatus.STOCK_REJECTED;
            default -> throw new IllegalArgumentException("Unknown distribution status: " + status);
        };
    }

    // Distributions matched by scope (locationEndScope keys on source_type +
    // source_id or destination_type + destination_id, so idx_wd_source /
    // idx_wd_destination is used; forWarehouseScope uses idx_wd_requested_by /
    // idx_wd_destination), optionally narrowed by search (allocation no. or either
    // store's name), current status, allocation date and exact source /
    // destination store id.
    private static Specification<WarehouseDistribution> distributionListSpec(
            Specification<WarehouseDistribution> scope,
            String term,
            DistributionStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String sourceId,
            String destinationId) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(scope.toPredicate(root, query, cb));

            if (sourceId != null) {
                predicates.add(cb.equal(root.get("sourceId"), sourceId));
            }

            if (destinationId != null) {
                predicates.add(cb.equal(root.get("destinationId"), destinationId));
            }

            if (!term.isEmpty()) {
                // Store names live on the warehouse / pharmacy tables, so they are
                // matched with EXISTS subqueries rather than joins.
                predicates.add(cb.or(
                        FuzzySearch.anyContains(cb, term, root.get("allocationNo")),
                        storeNameMatches(root.get("sourceType"), root.get("sourceId"), term, query, cb),
                        storeNameMatches(root.get("destinationType"), root.get("destinationId"), term, query, cb)));
            }

            if (status != null) {
                // Current status = the status row with the highest id for this
                // distribution (same rule as findLatestStatuses and the KPI counts).
                Subquery<Long> latestId = query.subquery(Long.class);
                Root<WarehouseDistributionStatus> s2 = latestId.from(WarehouseDistributionStatus.class);
                latestId.select(cb.max(s2.get("warehouseDistributionStatusId")))
                        .where(cb.equal(s2.get("warehouseDistribution"), root));

                Subquery<Long> latestMatches = query.subquery(Long.class);
                Root<WarehouseDistributionStatus> s = latestMatches.from(WarehouseDistributionStatus.class);
                latestMatches.select(cb.literal(1L))
                        .where(
                                cb.equal(s.get("warehouseDistribution"), root),
                                cb.equal(s.get("warehouseDistributionStatus"), status),
                                cb.equal(s.get("warehouseDistributionStatusId"), latestId));

                predicates.add(cb.exists(latestMatches));
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("allocationDate"), fromDate.atStartOfDay()));
            }

            if (toDate != null) {
                predicates.add(cb.lessThan(
                        root.get("allocationDate"), toDate.plusDays(1).atStartOfDay()));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    // True when the store at (type, id) — a warehouse or a pharmacy — has a name
    // containing the normalized term.
    private static Predicate storeNameMatches(
            Path<LocationType> type, Path<String> id, String term,
            CriteriaQuery<?> query, CriteriaBuilder cb) {

        Subquery<Long> warehouseMatch = query.subquery(Long.class);
        Root<Warehouse> w = warehouseMatch.from(Warehouse.class);
        warehouseMatch.select(cb.literal(1L)).where(
                cb.equal(w.get("warehouseId"), id),
                FuzzySearch.anyContains(cb, term, w.get("warehouseName")));

        Subquery<Long> pharmacyMatch = query.subquery(Long.class);
        Root<PharmacyDetails> p = pharmacyMatch.from(PharmacyDetails.class);
        pharmacyMatch.select(cb.literal(1L)).where(
                cb.equal(p.get("pharmacyId"), id),
                FuzzySearch.anyContains(cb, term, p.get("pharmacyName")));

        return cb.or(
                cb.and(cb.equal(type, LocationType.WAREHOUSE), cb.exists(warehouseMatch)),
                cb.and(cb.equal(type, LocationType.PHARMACY), cb.exists(pharmacyMatch)));
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseDistributionDestinationKpiResponse getDestinationKpis(UserDetails user) {
        // The acting location may be a warehouse OR a pharmacy — every KPI below is
        // scoped to it as the DESTINATION of a distribution.
        LocationContext ctx = locationContextResolver.resolve(user);

        // "Today" is the acting server day: [startOfDay, startOfNextDay).
        LocalDate today = LocalDate.now();
        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime startOfNextDay = today.plusDays(1).atStartOfDay();

        // Dispatched to this location but not yet received/rejected.
        long pendingReceipts = statusRepository.countByDestinationAndLatestStatus(
                ctx.getType(), ctx.getLocationId(), DistributionStatus.PRODUCTS_DISPATCHED);

        // Distributions this location received today.
        long receivedToday = statusRepository.countByDestinationAndStatusInPeriod(
                ctx.getType(), ctx.getLocationId(), DistributionStatus.STOCK_RECEIVED,
                startOfDay, startOfNextDay);

        // Total quantity of products those receipts brought in today.
        long productsReceivedToday = detailsRepository.sumReceivedQuantityByDestinationInPeriod(
                ctx.getType(), ctx.getLocationId(), DistributionStatus.STOCK_RECEIVED,
                startOfDay, startOfNextDay);

        WarehouseDistributionDestinationKpiResponse res =
                new WarehouseDistributionDestinationKpiResponse();
        res.setPendingReceipts(pendingReceipts);
        res.setReceivedToday(receivedToday);
        res.setProductsReceivedToday(productsReceivedToday);
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseDistributionSourceKpiResponse getSourceKpis(UserDetails user) {
        // The acting location may be a warehouse OR a pharmacy — every KPI below is
        // scoped to it as the SOURCE of a distribution, counted by current status.
        LocationContext ctx = locationContextResolver.resolve(user);

        long readyToDispatch = statusRepository.countBySourceAndLatestStatus(
                ctx.getType(), ctx.getLocationId(), DistributionStatus.DISTRIBUTION_CREATED);
        long pendingReceipt = statusRepository.countBySourceAndLatestStatus(
                ctx.getType(), ctx.getLocationId(), DistributionStatus.PRODUCTS_DISPATCHED);
        long completed = statusRepository.countBySourceAndLatestStatus(
                ctx.getType(), ctx.getLocationId(), DistributionStatus.STOCK_RECEIVED);

        WarehouseDistributionSourceKpiResponse res =
                new WarehouseDistributionSourceKpiResponse();
        res.setReadyToDispatch(readyToDispatch);
        res.setPendingReceipt(pendingReceipt);
        res.setCompleted(completed);
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseDistributionRequestedByKpiResponse getRequestedByKpis(UserDetails user) {
        // Scoped to the warehouse the acting user is operating as — the same id stored
        // as allocationRequestedBy at create time.
        String requestedBy = actingWarehouseId(user);

        long totalTransfers = distributionRepository.countByAllocationRequestedBy(requestedBy);
        long completed = statusRepository.countByAllocationRequestedByAndLatestStatus(
                requestedBy, DistributionStatus.STOCK_RECEIVED);
        long pending = statusRepository.countByAllocationRequestedByAndLatestStatus(
                requestedBy, DistributionStatus.PRODUCTS_DISPATCHED);
        long readyToDispatch = statusRepository.countByAllocationRequestedByAndLatestStatus(
                requestedBy, DistributionStatus.DISTRIBUTION_CREATED);

        WarehouseDistributionRequestedByKpiResponse res =
                new WarehouseDistributionRequestedByKpiResponse();
        res.setTotalTransfers(totalTransfers);
        res.setCompleted(completed);
        res.setPending(pending);
        res.setReadyToDispatch(readyToDispatch);
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public StockIndentInvoiceResponse findStockIndentInvoice(
            String stockIndentNo, String pharmacyId, UserDetails user) {

        if (stockIndentNo == null || stockIndentNo.isBlank()) {
            throw new IllegalArgumentException("Stock indent ID is required");
        }

        Long orgId = organizationService.getUserOrganization(user.getUserId()).getOrganizationId();
        String requestedPharmacy = pharmacyId == null || pharmacyId.isBlank() ? null : pharmacyId;

        // Older indents can share a number (it used to restart per pharmacy): keep only this organization's
        // indents, and the chosen pharmacy's when one is given.
        List<StockIndent> matches = stockIndentRepository
                .findByStockIndentNoIgnoreCase(stockIndentNo.trim())
                .stream()
                .filter(si -> si.getFromPharmacyId() != null)
                .filter(si -> requestedPharmacy == null || requestedPharmacy.equals(si.getFromPharmacyId()))
                .filter(si -> pharmacyRepository.findById(si.getFromPharmacyId())
                        .map(PharmacyDetails::getOrganization)
                        .map(PharmacyOrganization::getOrganizationId)
                        .filter(orgId::equals)
                        .isPresent())
                .toList();

        if (matches.isEmpty()) {
            throw new ResourceNotFoundException("Stock indent not found: " + stockIndentNo.trim());
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException("Stock indent " + stockIndentNo.trim()
                    + " exists for more than one pharmacy; select the destination pharmacy first");
        }

        StockIndent indent = matches.get(0);
        StockIndentInvoiceResponse res = new StockIndentInvoiceResponse();
        res.setStockIndentId(indent.getStockIndentId());
        res.setStockIndentNo(indent.getStockIndentNo());
        res.setFromPharmacyId(indent.getFromPharmacyId());
        res.setFromPharmacyName(resolveStoreName(LocationType.PHARMACY, indent.getFromPharmacyId()));
        res.setPurchaseInvoiceNo(purchaseRepository.findByStockIndentId(indent.getStockIndentId())
                .map(Purchase::getInvoiceNo)
                .orElse(null));
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockIndentInvoiceProductResponse> getStockIndentInvoiceProducts(
            Long stockIndentId, String sourceWarehouseId, UserDetails user) {

        if (stockIndentId == null) {
            throw new IllegalArgumentException("Stock indent id is required");
        }
        if (sourceWarehouseId == null || sourceWarehouseId.isBlank()) {
            throw new IllegalArgumentException("Source warehouse is required");
        }

        StockIndent indent = stockIndentRepository.findByIdWithDetails(stockIndentId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock indent not found: " + stockIndentId));

        // Same scoping as the lookup and createAllocation: the indent's pharmacy and the
        // source warehouse must be in the caller's organization, and a warehouse
        // manager may only read stock of a warehouse they are mapped to.
        Long orgId = organizationService.getUserOrganization(user.getUserId()).getOrganizationId();
        if (indent.getFromPharmacyId() == null
                || !orgId.equals(organizationIdOf(LocationType.PHARMACY, indent.getFromPharmacyId()))) {
            throw new ResourceNotFoundException("Stock indent not found: " + stockIndentId);
        }
        if (!orgId.equals(organizationIdOf(LocationType.WAREHOUSE, sourceWarehouseId))) {
            throw new IllegalArgumentException("Source does not belong to your organization");
        }
        List<String> managedWarehouses = locationContextResolver.managedWarehouseIds(user);
        if (!managedWarehouses.isEmpty() && !managedWarehouses.contains(sourceWarehouseId)) {
            throw new IllegalArgumentException("You can only distribute from a warehouse you are mapped to");
        }

        // Requested per product, in base units. Indent quantities are in purchase units
        // of the requested packaging.
        Map<String, Long> requestedByProduct = new HashMap<>();
        for (StockIndentDetails d : indent.getStockIndentDetails()) {
            if (d.getProduct() == null || d.getRequestedQty() == null) continue;
            requestedByProduct.merge(d.getProduct().getProductId(),
                    d.getRequestedQty() * unitsPerPack(d.getPackaging()), Long::sum);
        }

        // Already allocated per product against this indent, ignoring allocations the
        // destination rejected.
        Map<String, Long> allocatedByProduct = new HashMap<>();
        for (WarehouseDistributionDetails line : detailsRepository.findByStockIndentId(stockIndentId)) {
            if (currentStatus(line.getWarehouseDistribution()) == DistributionStatus.STOCK_REJECTED) continue;
            if (line.getIssueQuantity() == null) continue;
            allocatedByProduct.merge(line.getProduct().getProductId(), line.getIssueQuantity(), Long::sum);
        }

        List<PurchaseDetails> purchaseLines =
                purchaseDetailsRepository.findByStockIndentIdWithProductGraph(stockIndentId);

        // Source-warehouse stock of every product on the invoice, read in one plain
        // (non-locking) query — this is a read-only view, unlike dispatch, which locks
        // the row it deducts from. Keyed by batch + packaging (packaging may be null).
        Set<String> productIds = purchaseLines.stream()
                .map(pd -> pd.getProduct().getProductId())
                .collect(Collectors.toSet());
        Map<String, Long> stockByBatchAndPackaging = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (WarehouseInventory inv : warehouseInventoryRepository
                    .findStockForProducts(sourceWarehouseId, productIds)) {
                if (inv.getBatch() == null || inv.getTotalStock() == null) continue;
                stockByBatchAndPackaging.merge(
                        stockKey(inv.getBatch().getBatchId(), inv.getPackaging()),
                        inv.getTotalStock(), Long::sum);
            }
        }

        List<StockIndentInvoiceProductResponse> rows = new ArrayList<>();
        for (PurchaseDetails pd : purchaseLines) {
            ProductDetails product = pd.getProduct();
            BatchDetails batch = pd.getBatch();
            // A warehouse purchase leaves the line's own packaging empty and books the
            // stock under the batch's packaging, so that is the one to match and show.
            PackagingDetails packaging = batch != null && batch.getPackagingDetails() != null
                    ? batch.getPackagingDetails()
                    : pd.getPackaging();
            long contains = unitsPerPack(packaging);
            String productId = product.getProductId();

            long requested = requestedByProduct.getOrDefault(productId, 0L);
            long allocated = allocatedByProduct.getOrDefault(productId, 0L);
            long available = batch == null ? 0L
                    : stockByBatchAndPackaging.getOrDefault(stockKey(batch.getBatchId(), packaging), 0L);

            StockIndentInvoiceProductResponse row = new StockIndentInvoiceProductResponse();
            row.setProductId(productId);
            row.setProductName(product.getProductName());
            row.setPackagingId(packaging == null ? null : packaging.getPackagingId());
            row.setBatchId(batch == null ? null : batch.getBatchId());
            row.setBatchNo(batch == null ? null : batch.getBatchNumber());
            row.setExpiryDate(batch == null ? null : batch.getExpiryDate());
            row.setPurchaseUnit(packaging == null ? null : packaging.getPurchaseUnit());
            row.setSmallestUnit(packaging == null || packaging.getPurchaseSmallestUnit() == null
                    ? null : packaging.getPurchaseSmallestUnit().getPurchaseSmallestUnitName());
            row.setUnitContains(contains);
            row.setPurchasedQty(pd.getPurchaseQuantity() == null ? 0L : pd.getPurchaseQuantity() * contains);
            row.setRequestedQty(requested);
            row.setAllocatedQty(allocated);
            row.setPendingQty(Math.max(0L, requested - allocated));
            row.setAvailableQty(Math.max(0L, available));
            rows.add(row);
        }
        return rows;
    }

    /**
     * After an allocation against a Stock Indent is saved: COMPLETED once every product
     * the indent asked for has been allocated in full (across all its non-rejected
     * allocations), otherwise PARTIALLY_ALLOCATED. Quantities are compared in base
     * units, since the indent asks in packs and allocations are kept in base units.
     * A CLOSED indent keeps its status.
     */
    private void updateStockIndentAllocationStatus(Long stockIndentId, LocalDateTime now) {
        StockIndent indent = stockIndentRepository.findByIdWithDetails(stockIndentId).orElse(null);
        if (indent == null || STOCK_INDENT_CLOSED.equalsIgnoreCase(indent.getStockIndentStatus())) {
            return;
        }

        Map<String, Long> requestedByProduct = new HashMap<>();
        for (StockIndentDetails d : indent.getStockIndentDetails()) {
            if (d.getProduct() == null || d.getRequestedQty() == null || d.getRequestedQty() <= 0) continue;
            requestedByProduct.merge(d.getProduct().getProductId(),
                    d.getRequestedQty() * unitsPerPack(d.getPackaging()), Long::sum);
        }

        // The JPQL query flushes first, so it already sees the lines just saved.
        Map<String, Long> allocatedByProduct = new HashMap<>();
        for (WarehouseDistributionDetails line : detailsRepository.findByStockIndentId(stockIndentId)) {
            if (currentStatus(line.getWarehouseDistribution()) == DistributionStatus.STOCK_REJECTED) continue;
            if (line.getIssueQuantity() == null) continue;
            allocatedByProduct.merge(line.getProduct().getProductId(), line.getIssueQuantity(), Long::sum);
        }

        boolean fullyAllocated = !requestedByProduct.isEmpty()
                && requestedByProduct.entrySet().stream()
                        .allMatch(e -> allocatedByProduct.getOrDefault(e.getKey(), 0L) >= e.getValue());

        indent.setStockIndentStatus(fullyAllocated ? STOCK_INDENT_COMPLETED : STOCK_INDENT_PARTIALLY_ALLOCATED);
        indent.setLastUpdatedOn(now);
        stockIndentRepository.save(indent);
        log.info("Stock indent {} is now {}", stockIndentId, indent.getStockIndentStatus());
    }

    private static String stockKey(String batchId, PackagingDetails packaging) {
        return batchId + "|" + (packaging == null ? "" : packaging.getPackagingId());
    }

    private static long unitsPerPack(PackagingDetails packaging) {
        Long contains = packaging == null ? null : packaging.getPurchaseUnitContains();
        return contains == null || contains <= 0 ? 1L : contains;
    }

    // Statuses are appended per transition, so the last one is the current one.
    private static DistributionStatus currentStatus(WarehouseDistribution dist) {
        List<WarehouseDistributionStatus> statuses = dist.getStatuses();
        return statuses == null || statuses.isEmpty()
                ? null
                : statuses.get(statuses.size() - 1).getWarehouseDistributionStatus();
    }

    @Override
    @Transactional(readOnly = true)
    public String peekNextAllocationNo(UserDetails user) {
        // Preview the next number for the acting user's organization — same sequence
        // the authoritative number will be drawn from at create time.
        Long organizationId = organizationService.getUserOrganization(user.getUserId())
                .getOrganizationId();
        return allocationNoGenerator.generate(organizationId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DamagedStockResponse> getDamagedStockNotReturned(UserDetails user) {
        // Scope to the acting location (X-Pharmacy-Id / X-Warehouse-Id or the user's only
        // location) as the DESTINATION: damaged stock is recorded by the receiver, and only
        // the receiver may return it. Without this the list spanned every organization.
        LocationContext ctx = locationContextResolver.resolve(user);
        // Partially returned lines still have damaged stock outstanding, so they stay on the list.
        List<WarehouseDistributionDetails> lines =
                detailsRepository.findDamagedStockByDestinationAndReturnStatus(
                        ctx.getType(), ctx.getLocationId(),
                        List.of(DamagedReturnStatus.NOT_RETURNED, DamagedReturnStatus.PARTIALLY_RETURNED));
        return lines.stream().map(this::toDamagedStockResponse).toList();
    }

    private DamagedStockResponse toDamagedStockResponse(WarehouseDistributionDetails line) {
        DamagedStockResponse dto = new DamagedStockResponse();
        dto.setWarehouseDistributionDetailsId(line.getWarehouseDistributionDetailsId());
        
        WarehouseDistribution dist = line.getWarehouseDistribution();
        if (dist != null) {
            dto.setTransferNo(dist.getAllocationNo());
            dto.setTransferDate(dist.getAllocationDate());
            dto.setFromStore(resolveStoreName(dist.getSourceType(), dist.getSourceId()));
        }
        
        ProductDetails product = line.getProduct();
        if (product != null) {
            dto.setProductName(product.getProductName());
        }
        
        BatchDetails batch = line.getBatch();
        if (batch != null) {
            dto.setBatchNo(batch.getBatchNumber());
            dto.setExpiryDate(batch.getExpiryDate());
        }
        
        PackagingDetails packaging = line.getPackaging();
        if (packaging != null) {
            String unit = packaging.getPurchaseUnit();
            if (packaging.getPurchaseUnitContains() != null) {
                unit += " (" + packaging.getPurchaseUnitContains() + ")";
            }
            dto.setPurchaseUnit(unit);
        }
        
        dto.setDamagedQty(line.getDamagedQuantity());
        dto.setStockReturnStatus(line.getStockReturnStatus());

        return dto;
    }

    /**
     * Turns a page of distributions into summary rows for {@code warehouseId}. The
     * line totals, latest status and store names are each fetched in one bulk query
     * scoped to these distributions, so there is no per-row (N+1) lookup.
     */
    private List<WarehouseDistributionSummaryResponse> toSummaries(
            List<WarehouseDistribution> distributions, String warehouseId) {
        if (distributions.isEmpty()) {
            return List.of();
        }

        List<Long> distributionIds = distributions.stream()
                .map(WarehouseDistribution::getWarehouseDistributionId)
                .toList();

        // Line totals (products count + issued quantity) per distribution — one
        // grouped query scoped to this page instead of iterating lines per row.
        Map<Long, WarehouseDistributionDetailsRepository.DistributionLineAggregate> aggByDist =
                detailsRepository.aggregateLinesByDistribution(distributionIds).stream()
                        .collect(Collectors.toMap(
                                WarehouseDistributionDetailsRepository.DistributionLineAggregate::getDistributionId,
                                agg -> agg));

        // Latest status per distribution — one query for this page.
        Map<Long, DistributionStatus> statusByDist =
                statusRepository.findLatestStatuses(distributionIds).stream()
                        .collect(Collectors.toMap(
                                s -> s.getWarehouseDistribution().getWarehouseDistributionId(),
                                WarehouseDistributionStatus::getWarehouseDistributionStatus));

        // Resolve both ends to a store name, fetching every referenced warehouse and
        // pharmacy in bulk rather than one lookup per row.
        Set<String> warehouseIds = new HashSet<>();
        Set<String> pharmacyIds = new HashSet<>();
        for (WarehouseDistribution d : distributions) {
            collectStoreId(d.getSourceType(), d.getSourceId(), warehouseIds, pharmacyIds);
            collectStoreId(d.getDestinationType(), d.getDestinationId(), warehouseIds, pharmacyIds);
        }
        Map<String, String> warehouseNames = warehouseRepository.findAllById(warehouseIds).stream()
                .collect(Collectors.toMap(Warehouse::getWarehouseId, Warehouse::getWarehouseName));
        Map<String, String> pharmacyNames = pharmacyRepository.findAllById(pharmacyIds).stream()
                .collect(Collectors.toMap(PharmacyDetails::getPharmacyId, PharmacyDetails::getPharmacyName));

        return distributions.stream()
                .map(d -> toSummary(d, warehouseId,
                        aggByDist.get(d.getWarehouseDistributionId()),
                        statusByDist.get(d.getWarehouseDistributionId()),
                        warehouseNames, pharmacyNames))
                .toList();
    }

    // The warehouse the acting user is operating as — the same id stored as
    // allocationRequestedBy at create time — so list screens never load the whole table.
    private String actingWarehouseId(UserDetails user) {
        return locationContextResolver.resolve(user).getLocationId();
    }

    // ---- helpers -------------------------------------------------------------

    private String actorOf(UserDetails user) {
        return String.valueOf(user.getUserId());
    }

    /**
     * Business rules for a new allocation: endpoints exist, both ends belong to the
     * acting user's organization, a warehouse manager may only ship from their own
     * warehouse, a warehouse may only ship to pharmacies it serves (the pharmacy ->
     * warehouse link from step 3), and every line carries a positive quantity.
     */
    private void validateAllocation(WarehouseDistributionRequest request, UserDetails user) {

        if (request.getSourceType() == null
                || request.getSourceId() == null || request.getSourceId().isBlank()) {
            throw new IllegalArgumentException("Source type and id are required");
        }
        if (request.getDestinationType() == null
                || request.getDestinationId() == null || request.getDestinationId().isBlank()) {
            throw new IllegalArgumentException("Destination type and id are required");
        }
        if (request.getSourceType() == request.getDestinationType()
                && request.getSourceId().equals(request.getDestinationId())) {
            throw new IllegalArgumentException("Source and destination must be different");
        }

        // Both ends must belong to the acting user's organization.
        Long orgId = organizationService.getUserOrganization(user.getUserId()).getOrganizationId();
        if (!orgId.equals(organizationIdOf(request.getSourceType(), request.getSourceId()))) {
            throw new IllegalArgumentException("Source does not belong to your organization");
        }
        if (!orgId.equals(organizationIdOf(request.getDestinationType(), request.getDestinationId()))) {
            throw new IllegalArgumentException("Destination does not belong to your organization");
        }

        // A warehouse manager may only ship from a warehouse they are mapped to. This
        // only constrains a warehouse-sourced allocation — a pharmacy-to-pharmacy
        // transfer has no warehouse involved at all, so it is not subject to this rule
        // even when the acting user happens to also manage a warehouse.
        if (request.getSourceType() == LocationType.WAREHOUSE) {
            List<String> managedWarehouses = locationContextResolver.managedWarehouseIds(user);
            if (!managedWarehouses.isEmpty() && !managedWarehouses.contains(request.getSourceId())) {
                throw new IllegalArgumentException(
                        "You can only distribute from a warehouse you are mapped to");
            }
        }

        // Warehouse -> pharmacy: the pharmacy must be served by the source warehouse.
        if (request.getSourceType() == LocationType.WAREHOUSE
                && request.getDestinationType() == LocationType.PHARMACY) {
            PharmacyDetails dest = pharmacyRepository.findById(request.getDestinationId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Pharmacy not found: " + request.getDestinationId()));
            if (dest.getWarehouse() == null
                    || !request.getSourceId().equals(dest.getWarehouse().getWarehouseId())) {
                throw new IllegalArgumentException(
                        "Pharmacy " + request.getDestinationId()
                                + " is not served by warehouse " + request.getSourceId());
            }
        }

        // A linked stock indent, when given, must exist.
        if (request.getStockIndentId() != null
                && !stockIndentRepository.existsById(request.getStockIndentId())) {
            throw new ResourceNotFoundException("Stock indent not found: " + request.getStockIndentId());
        }

        for (WarehouseDistributionLineRequest line : request.getLines()) {
            if (line.getIssueQuantity() == null || line.getIssueQuantity() <= 0) {
                throw new IllegalArgumentException("Issue quantity must be positive for every line");
            }
        }
    }

    private Long organizationIdOf(LocationType type, String id) {
        PharmacyOrganization org;
        if (type == LocationType.WAREHOUSE) {
            Warehouse warehouse = warehouseRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found: " + id));
            org = warehouse.getOrganization();
        } else {
            PharmacyDetails pharmacy = pharmacyRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Pharmacy not found: " + id));
            org = pharmacy.getOrganization();
        }
        return org == null ? null : org.getOrganizationId();
    }

    private List<WarehouseDistributionDetails> linesOf(Long distributionId) {
        return detailsRepository.findByWarehouseDistribution_WarehouseDistributionId(distributionId);
    }

    /**
     * Throws unless the distribution's current status equals {@code expected}.
     */
    private void requireStatus(Long distributionId, DistributionStatus expected, String action) {
        DistributionStatus current = currentStatusOrNull(distributionId);
        if (current != expected) {
            throw new IllegalStateException(
                    "Cannot " + action + " distribution " + distributionId
                            + ": expected status " + expected + " but was " + current);
        }
    }

    private DistributionStatus currentStatusOrNull(Long distributionId) {
        return statusRepository
                .findFirstByWarehouseDistribution_WarehouseDistributionIdOrderByWarehouseDistributionStatusIdDesc(distributionId)
                .map(WarehouseDistributionStatus::getWarehouseDistributionStatus)
                .orElse(null);
    }

    private void appendStatus(WarehouseDistribution dist, DistributionStatus status,
                              String actor, LocalDateTime at) {
        WarehouseDistributionStatus row = new WarehouseDistributionStatus();
        row.setWarehouseDistribution(dist);
        row.setWarehouseDistributionStatus(status);
        row.setCreatedBy(actor);
        row.setCreatedAt(at);
        statusRepository.save(row);
    }

    private WarehouseDistribution getOrThrow(Long id) {
        return distributionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Distribution not found: " + id));
    }

    private WarehouseDistributionResponse toResponse(WarehouseDistribution dist,
                                                     List<WarehouseDistributionDetails> lines,
                                                     List<WarehouseDistributionStatus> statusHistory,
                                                     DistributionStatus currentStatus) {
        WarehouseDistributionResponse res = new WarehouseDistributionResponse();
        res.setWarehouseDistributionId(dist.getWarehouseDistributionId());
        res.setAllocationMode(dist.getAllocationMode());
        res.setAllocationNo(dist.getAllocationNo());
        res.setAllocationDate(dist.getAllocationDate());
        res.setDistributionType(dist.getDistributionType());
        res.setReference(dist.getReference());
        res.setRemarks(dist.getRemarks());
        res.setStockIndentId(dist.getStockIndentId());
        res.setPurchaseInvoiceNo(dist.getPurchaseInvoiceNo());
        res.setSourceType(dist.getSourceType());
        res.setSourceId(dist.getSourceId());
        res.setSourceName(resolveStoreName(dist.getSourceType(), dist.getSourceId()));
        res.setDestinationType(dist.getDestinationType());
        res.setDestinationId(dist.getDestinationId());
        res.setDestinationName(resolveStoreName(dist.getDestinationType(), dist.getDestinationId()));
        res.setAllocationRequestedBy(dist.getAllocationRequestedBy());
        res.setCurrentStatus(currentStatus);
        res.setCreatedBy(dist.getCreatedBy());
        res.setCreatedAt(dist.getCreatedAt());
        res.setLines(lines.stream().map(this::toLineResponse).toList());
        res.setStatuses(statusHistory.stream().map(this::toStatusResponse).toList());
        return res;
    }

    private WarehouseDistributionStatusResponse toStatusResponse(WarehouseDistributionStatus status) {
        WarehouseDistributionStatusResponse dto = new WarehouseDistributionStatusResponse();
        dto.setWarehouseDistributionStatusId(status.getWarehouseDistributionStatusId());
        dto.setStatus(status.getWarehouseDistributionStatus());
        dto.setCreatedBy(status.getCreatedBy());
        dto.setCreatedAt(status.getCreatedAt());
        return dto;
    }

    private WarehouseDistributionSummaryResponse toSummary(
            WarehouseDistribution d,
            String warehouseId,
            WarehouseDistributionDetailsRepository.DistributionLineAggregate agg,
            DistributionStatus currentStatus,
            Map<String, String> warehouseNames,
            Map<String, String> pharmacyNames) {
        WarehouseDistributionSummaryResponse row = new WarehouseDistributionSummaryResponse();
        row.setWarehouseDistributionId(d.getWarehouseDistributionId());
        row.setAllocationNo(d.getAllocationNo());
        row.setStockIndentId(d.getStockIndentId());
        row.setPurchaseInvoiceNo(d.getPurchaseInvoiceNo());
        // Incoming when this warehouse is the destination; otherwise it's the one
        // that requested/ships the stock.
        boolean incoming = d.getDestinationType() == LocationType.WAREHOUSE
                && warehouseId.equals(d.getDestinationId());
        row.setDirection(incoming ? "INCOMING" : "OUTGOING");
        row.setFromType(d.getSourceType());
        row.setFromId(d.getSourceId());
        row.setFromStore(storeName(d.getSourceType(), d.getSourceId(), warehouseNames, pharmacyNames));
        row.setToType(d.getDestinationType());
        row.setToId(d.getDestinationId());
        row.setToStore(storeName(d.getDestinationType(), d.getDestinationId(), warehouseNames, pharmacyNames));
        row.setProductsCount(agg == null ? 0L : agg.getProductsCount());
        row.setTotalIssueQuantity(agg == null ? 0L : agg.getTotalQuantity());
        row.setTotalDispatchedQuantity(agg == null ? 0L : agg.getDispatchedQuantity());
        row.setTotalReceivedQuantity(agg == null ? 0L : agg.getReceivedQuantity());
        row.setCurrentStatus(currentStatus);
        row.setAllocationDate(d.getAllocationDate());
        return row;
    }

    // Bucket a store id into the warehouse or pharmacy set by its location type, so
    // names can be resolved in two bulk lookups.
    private void collectStoreId(LocationType type, String id,
                                Set<String> warehouseIds, Set<String> pharmacyIds) {
        if (id == null || type == null) {
            return;
        }
        if (type == LocationType.WAREHOUSE) {
            warehouseIds.add(id);
        } else if (type == LocationType.PHARMACY) {
            pharmacyIds.add(id);
        }
    }

    private String storeName(LocationType type, String id,
                             Map<String, String> warehouseNames, Map<String, String> pharmacyNames) {
        if (id == null || type == null) {
            return null;
        }
        return type == LocationType.WAREHOUSE ? warehouseNames.get(id) : pharmacyNames.get(id);
    }

    // Resolve a single store's display name for the detail view (one lookup each for
    // source/destination — fine for a single distribution, unlike the bulk path used by
    // the list screen).
    private String resolveStoreName(LocationType type, String id) {
        if (id == null || type == null) {
            return null;
        }
        if (type == LocationType.WAREHOUSE) {
            return warehouseRepository.findById(id)
                    .map(Warehouse::getWarehouseName)
                    .orElse(null);
        }
        return pharmacyRepository.findById(id)
                .map(PharmacyDetails::getPharmacyName)
                .orElse(null);
    }

    private WarehouseDistributionLineResponse toLineResponse(WarehouseDistributionDetails line) {
        WarehouseDistributionLineResponse dto = new WarehouseDistributionLineResponse();
        dto.setWarehouseDistributionDetailsId(line.getWarehouseDistributionDetailsId());
        dto.setIssueQuantity(line.getIssueQuantity());
        dto.setDispatchedQuantity(line.getDispatchedQuantity());
        dto.setDispatchRemarks(line.getDispatchRemarks());
        dto.setReceivedQuantity(line.getReceivedQuantity());
        dto.setDamagedQuantity(line.getDamagedQuantity());
        dto.setStockReturnStatus(line.getStockReturnStatus());
        dto.setReceiveRemarks(line.getReceiveRemarks());

        ProductDetails product = line.getProduct();
        if (product != null) {
            dto.setProductId(product.getProductId());
            WarehouseDistributionLineResponse.ProductInfo p =
                    new WarehouseDistributionLineResponse.ProductInfo();
            p.setProductId(product.getProductId());
            p.setProductName(product.getProductName());
            p.setBrandName(product.getBrandName());
            p.setHsnNo(product.getHsnNo());
            p.setGstPercentage(product.getGstPercentage());
            dto.setProduct(p);
        }

        PackagingDetails packaging = line.getPackaging();
        if (packaging != null) {
            dto.setPackagingId(packaging.getPackagingId());
            WarehouseDistributionLineResponse.PackagingInfo pk =
                    new WarehouseDistributionLineResponse.PackagingInfo();
            pk.setPackagingId(packaging.getPackagingId());
            pk.setPurchaseUnit(packaging.getPurchaseUnit());
            pk.setPurchaseUnitContains(packaging.getPurchaseUnitContains());
            pk.setPurchaseSmallestUnit(packaging.getPurchaseSmallestUnit().getPurchaseSmallestUnitName());
            dto.setPackaging(pk);
        }

        BatchDetails batch = line.getBatch();
        if (batch != null) {
            dto.setBatchId(batch.getBatchId());
            WarehouseDistributionLineResponse.BatchInfo b =
                    new WarehouseDistributionLineResponse.BatchInfo();
            b.setBatchId(batch.getBatchId());
            b.setBatchNumber(batch.getBatchNumber());
            b.setManufacturingDate(batch.getManufacturingDate());
            b.setExpiryDate(batch.getExpiryDate());
            b.setMrp(batch.getMrp());
            b.setSellingPrice(batch.getSellingPrice());
            b.setPurchasePrice(batch.getPurchasePrice());
            b.setRackLocation(batch.getRackLocation());
            dto.setBatch(b);
        }
        return dto;
    }
}
