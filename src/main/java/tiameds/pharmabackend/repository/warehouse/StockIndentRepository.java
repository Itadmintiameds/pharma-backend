package tiameds.pharmabackend.repository.warehouse;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.warehouse.StockIndent;

import java.util.List;
import java.util.Optional;

@Repository
public interface StockIndentRepository extends JpaRepository<StockIndent, Long> {

    // Lines, products and packaging are shown with every indent, so they are
    // fetched with it instead of one lazy load per row.
    @Query("""
        SELECT DISTINCT si
        FROM StockIndent si
        LEFT JOIN FETCH si.stockIndentDetails d
        LEFT JOIN FETCH d.product
        LEFT JOIN FETCH d.packaging
        WHERE si.fromPharmacyId = :pharmacyId
        ORDER BY si.stockIndentId DESC
    """)
    List<StockIndent> findByFromPharmacyId(@Param("pharmacyId") String pharmacyId);

    @Query("""
        SELECT DISTINCT si
        FROM StockIndent si
        LEFT JOIN FETCH si.stockIndentDetails d
        LEFT JOIN FETCH d.product
        LEFT JOIN FETCH d.packaging
        WHERE si.toWarehouseId = :warehouseId
        ORDER BY si.stockIndentId DESC
    """)
    List<StockIndent> findByToWarehouseId(@Param("warehouseId") String warehouseId);

    // Indent numbers restart per pharmacy, so one number can match several
    // indents; callers narrow the result by organization / pharmacy.
    List<StockIndent> findByStockIndentNoIgnoreCase(String stockIndentNo);

    @Query("""
        SELECT si
        FROM StockIndent si
        LEFT JOIN FETCH si.stockIndentDetails d
        LEFT JOIN FETCH d.product
        LEFT JOIN FETCH d.packaging
        WHERE si.stockIndentId = :stockIndentId
    """)
    Optional<StockIndent> findByIdWithDetails(@Param("stockIndentId") Long stockIndentId);

    // Incremental stock-indent-number sequence, scoped per pharmacy (mirrors
    // WarehouseReturnRepository.findLatestStockReturnNo).
    @Query("""
        SELECT si.stockIndentNo
        FROM StockIndent si
        WHERE si.stockIndentNo LIKE CONCAT(:prefix, '%')
          AND si.fromPharmacyId = :pharmacyId
        ORDER BY si.stockIndentNo DESC
    """)
    List<String> findLatestStockIndentNo(
            @Param("prefix") String prefix,
            @Param("pharmacyId") String pharmacyId,
            Pageable pageable);
}
