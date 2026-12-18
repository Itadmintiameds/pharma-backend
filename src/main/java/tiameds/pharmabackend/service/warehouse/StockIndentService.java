package tiameds.pharmabackend.service.warehouse;

import tiameds.pharmabackend.dto.warehouse.StockIndentDto;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface StockIndentService {

    // Raises a stock indent (a request for stock) from the user's selected
    // pharmacy to a warehouse in the same organization.
    StockIndentDto createStockIndent(StockIndentDto stockIndentDto, UserDetails user);

    // A pharmacy sees the indents it raised; a warehouse sees the indents sent to it.
    List<StockIndentDto> getAllStockIndents(UserDetails user);

    // Same visibility as getAll: the requesting pharmacy or the receiving warehouse.
    StockIndentDto getStockIndentById(Long stockIndentId, UserDetails user);

    // Closes an open indent with the given closureReason: status moves to CLOSED
    // and lastUpdatedOn is stamped. Only a SUPER ADMIN (same organization) or a
    // WAREHOUSE MANAGER (of the indent's warehouse) may close it.
    StockIndentDto closeStockIndent(
            Long stockIndentId,
            StockIndentDto stockIndentDto,
            UserDetails user);
}
