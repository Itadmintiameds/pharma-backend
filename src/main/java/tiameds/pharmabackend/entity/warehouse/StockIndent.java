package tiameds.pharmabackend.entity.warehouse;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "pharma_stock_indent")
public class StockIndent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "stock_indent_id")
    private Long stockIndentId;

    @Column(name = "from_pharmacy_id")
    private String fromPharmacyId;

    @Column(name = "to_warehouse_id")
    private String toWarehouseId;

    @Column(name = "stock_indent_no")
    private String stockIndentNo;

    @Column(name = "stock_indent_date")
    private LocalDateTime stockIndentDate;

    @Column(name = "requested_by")
    private String requestedBy;

    @Column(name = "requested_to")
    private String requestedTo;

    @Column(name = "total_products")
    private Long totalProducts;

    @Column(name = "last_updated_on")
    private LocalDateTime lastUpdatedOn;

    @Column(name = "stock_indent_status")
    private String stockIndentStatus;

    @Column(name = "stock_indent_remarks")
    private String stockIndentRemarks;

    @Column(name = "closure_reason")
    private String closureReason;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "modified_by")
    private String modifiedBy;

    @Column(name = "modified_at")
    private LocalDateTime modifiedAt;

    @OneToMany(
            mappedBy = "stockIndent",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    @JsonIgnore
    private List<StockIndentDetails> stockIndentDetails = new ArrayList<>();
}
