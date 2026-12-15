package tiameds.pharmabackend.service.warehouse;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.warehouse.WarehouseReturnDto;
import tiameds.pharmabackend.entity.UserDetails;

import java.time.LocalDate;

public interface WarehouseReturnService {

    // Raises a stock return from the user's selected pharmacy to a warehouse.
    WarehouseReturnDto createWarehouseReturn(WarehouseReturnDto warehouseReturnDto, UserDetails user);

    // One page of returns, newest first. A pharmacy sees the returns it raised;
    // a warehouse sees the returns sent to it. search matches the return no.,
    // product name and batch no.; stockReturnType and status are skipped when
    // blank or "All"; fromDate / toDate bound stockReturnDate (whole days).
    // fromPharmacyId, when given, narrows a warehouse's returns to the ones
    // sent by that pharmacy; ignored for a pharmacy caller.
    PageResponse<WarehouseReturnDto> getAllWarehouseReturns(
            UserDetails user,
            int page,
            int size,
            String search,
            String stockReturnType,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            String fromPharmacyId);

    // Same visibility as getAll: the sending pharmacy or the receiving warehouse.
    WarehouseReturnDto getWarehouseReturnById(Long warehouseReturnId, UserDetails user);

    // Sends a DRAFT return to the warehouse: every line is dispatched at its full
    // return quantity, taken out of the pharmacy's inventory, and the return moves
    // to PENDING_RECEIPT.
//    WarehouseReturnDto dispatchWarehouseReturn(Long warehouseReturnId, UserDetails user);

    // Records what the warehouse received against a Pending Receipt return:
    // per-line received / not received quantities and the header totals, then
    // moves the return to Complete.
    WarehouseReturnDto receiveWarehouseReturn(
            Long warehouseReturnId,
            WarehouseReturnDto warehouseReturnDto,
            UserDetails user);

    WarehouseReturnDto updateWarehouseReturn(
            Long warehouseReturnId,
            WarehouseReturnDto warehouseReturnDto,
            UserDetails user
    );
}
