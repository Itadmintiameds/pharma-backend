package tiameds.pharmabackend.service.warehouse;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionDispatchRequest;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionReceiveRequest;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionDestinationKpiResponse;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionFilterOptionsDto;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionListFilter;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionRequest;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionRequestedByKpiResponse;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionResponse;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionSourceKpiResponse;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionSummaryResponse;
import tiameds.pharmabackend.dto.warehouse.WarehouseDistributionLineResponse;
import tiameds.pharmabackend.dto.warehouse.DamagedStockResponse;
import tiameds.pharmabackend.dto.warehouse.StockIndentInvoiceProductResponse;
import tiameds.pharmabackend.dto.warehouse.StockIndentInvoiceResponse;
import tiameds.pharmabackend.entity.UserDetails;

import java.time.LocalDate;
import java.util.List;

/**
 * Orchestrates a stock transfer across its lifecycle. Each state transition is a
 * separate call so it can be triggered independently by the UI:
 * <pre>
 *   createAllocation  -> DISTRIBUTION_CREATED
 *   dispatch          -> PRODUCTS_DISPATCHED   (source stock leaves)
 *   receive           -> STOCK_RECEIVED        (destination stock arrives)
 * </pre>
 * Works for warehouse->pharmacy and pharmacy->pharmacy without branching, because
 * the inventory legs are resolved from the distribution's source/destination
 * {@code LocationType} via {@code InventoryAdjusters}.
 */
public interface WarehouseDistributionService {

    /** Persist the allocation header + lines and record DISTRIBUTION_CREATED. */
    WarehouseDistributionResponse createAllocation(WarehouseDistributionRequest request, UserDetails user);

    /**
     * Look up a Stock Indent by number within the acting user's organization and
     * return the invoice number of the purchase linked to it. Indent numbers used to restart
     * per pharmacy, so for older indents {@code pharmacyId} (optional) narrows the match to one
     * pharmacy's indent when the same number exists for several.
     */
    StockIndentInvoiceResponse findStockIndentInvoice(String stockIndentNo, String pharmacyId, UserDetails user);

    /**
     * Lines of the purchase linked to a Stock Indent, each with the indent's requested,
     * already-allocated and pending quantity for its product and the stock of its batch
     * available in {@code sourceWarehouseId}. All quantities are in base units.
     */
    List<StockIndentInvoiceProductResponse> getStockIndentInvoiceProducts(
            Long stockIndentId, String sourceWarehouseId, UserDetails user);

    /**
     * OUT leg: deduct dispatched quantities from the source, record PRODUCTS_DISPATCHED.
     * The request carries the quantities actually shipped (which may be less than the
     * issued quantity) and an optional per-line remark; any line omitted from it
     * defaults to its issued quantity. Pass {@code null} to dispatch every line in full.
     */
    void dispatch(Long distributionId, WarehouseDistributionDispatchRequest request, UserDetails user);

    /**
     * IN leg: add received quantities to the destination, record STOCK_RECEIVED.
     * The request carries the products/quantities that actually arrived; any
     * dispatched line omitted from it defaults to its dispatched quantity. Pass
     * {@code null} to receive every line at its dispatched quantity.
     */
    void receive(Long distributionId, WarehouseDistributionReceiveRequest request, UserDetails user);

    /** Read one distribution with its lines and current status. */
    WarehouseDistributionResponse getById(Long distributionId);

    /**
     * Allocations raised against a Stock Indent (newest first), each with its lines.
     * The caller must be able to open the indent itself.
     */
    List<WarehouseDistributionResponse> getByStockIndentId(Long stockIndentId, UserDetails user);

    /**
     * One page of the distributions the acting user's warehouse is involved in —
     * outgoing (allocationRequestedBy) plus incoming (it is the destination) — as
     * compact summary rows (both ends resolved to their store name, product/quantity
     * totals and latest status), newest first. search matches allocation no. and the
     * source / destination store name; status is the current status (constant or
     * screen label; "All" or blank = no filter); fromDate / toDate bound
     * allocationDate, both days included; sourceId / destinationId are exact store ids.
     */
    PageResponse<WarehouseDistributionSummaryResponse> getAll(
            UserDetails user, int page, int size, WarehouseDistributionListFilter filter);

    /**
     * Source and destination store choices for {@link #getAll}'s filters: every store
     * that appears at either end of the acting warehouse's list, with its name.
     */
    WarehouseDistributionFilterOptionsDto getListFilterOptions(UserDetails user);

    /**
     * One page of summary rows for distributions shipped FROM the acting location
     * (source), newest first. search matches allocation no. and the source /
     * destination store name; status is the current (latest) status, as the enum
     * constant or the screen label ("Ready to Dispatch", "Pending Receipt",
     * "Completed", "Rejected"); "All" or blank = no filter. fromDate / toDate bound
     * allocationDate, both days included.
     */
    PageResponse<WarehouseDistributionSummaryResponse> getBySource(
            UserDetails user, int page, int size, String search, String status,
            LocalDate fromDate, LocalDate toDate);

    /**
     * One page of summary rows for distributions shipped TO the acting location
     * (destination), newest first. Same filters as {@link #getBySource}.
     */
    PageResponse<WarehouseDistributionSummaryResponse> getByDestination(
            UserDetails user, int page, int size, String search, String status,
            LocalDate fromDate, LocalDate toDate);

    /**
     * KPI figures for the destination screen, scoped to the acting location as the
     * distribution destination: pending receipts (currently PRODUCTS_DISPATCHED),
     * distributions received today, and total products received today.
     */
    WarehouseDistributionDestinationKpiResponse getDestinationKpis(UserDetails user);

    /**
     * KPI figures for the source screen, scoped to the acting location as the
     * distribution source, counting distributions by current status: ready to dispatch
     * (DISTRIBUTION_CREATED), pending receipt (PRODUCTS_DISPATCHED) and completed
     * (STOCK_RECEIVED).
     */
    WarehouseDistributionSourceKpiResponse getSourceKpis(UserDetails user);

    /**
     * KPI figures for the "my requests" screen, scoped to the acting warehouse as the
     * requesting warehouse (allocationRequestedBy): all-time total transfers plus
     * counts by current status — completed (STOCK_RECEIVED), pending
     * (PRODUCTS_DISPATCHED) and ready to dispatch (DISTRIBUTION_CREATED).
     */
    WarehouseDistributionRequestedByKpiResponse getRequestedByKpis(UserDetails user);

    /**
     * Next allocation number for the UI to display on a blank create form,
     * scoped to the acting user's organization (each organization has its own
     * sequence). Preview only — the authoritative number is assigned at create time.
     */
    String peekNextAllocationNo(UserDetails user);

    /**
     * Get product details for distribution lines with damaged quantity > 0 that are Not
     * Returned or Partially Returned, received by the acting location (destination).
     */
    List<DamagedStockResponse> getDamagedStockNotReturned(UserDetails user);
}
