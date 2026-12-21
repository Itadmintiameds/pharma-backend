package tiameds.pharmabackend.dto.warehouse;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StockIndentDetailsDto {

    private Long stockIndentDetailsId;
    private Long stockIndentId;
    private String productId;
    private String productName;
    private String packagingId;
    private Long requestedQty;
    private String createdBy;
    private LocalDateTime createdAt;
    private String modifiedBy;
    private LocalDateTime modifiedAt;
}
