package tiameds.pharmabackend.service.purchase;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.purchase.StockAdjustmentDto;
import tiameds.pharmabackend.dto.purchase.StockAdjustmentKpiResponse;
import tiameds.pharmabackend.entity.UserDetails;

public interface StockAdjustmentService {

    // Adds or removes stock (per adjustmentType) at the caller's current
    // location — warehouse or pharmacy — and records the adjustment.
    StockAdjustmentDto createStockAdjustment(StockAdjustmentDto stockAdjustmentDto, UserDetails user);

    // One page of the adjustments raised at the caller's current location,
    // newest first. search matches the adjustment no., product name and batch
    // no.; reason, when given, must match exactly.
    PageResponse<StockAdjustmentDto> getAllStockAdjustments(
            UserDetails user, int page, int size, String search, String reason);

    // Only an adjustment raised at the caller's current location is returned.
    StockAdjustmentDto getStockAdjustmentById(Long stockAdjustmentId, UserDetails user);

    StockAdjustmentKpiResponse getStockAdjustmentKpis(UserDetails user);

}
