package tiameds.pharmabackend.dto.warehouse;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class StockIndentDto {

    private Long stockIndentId;
    private String fromPharmacyId;
    private String toWarehouseId;
    private String stockIndentNo;
    private LocalDateTime stockIndentDate;
    private String requestedBy;
    private String requestedTo;
    private Long totalProducts;
    private LocalDateTime lastUpdatedOn;
    private String stockIndentStatus;
    private String stockIndentRemarks;
    private String closureReason;
    private String createdBy;
    private LocalDateTime createdAt;
    private String modifiedBy;
    private LocalDateTime modifiedAt;
    private List<StockIndentDetailsDto> stockIndentDetails;

}
