package tiameds.pharmabackend.repository.warehouse;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.warehouse.WarehouseReturn;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface WarehouseReturnRepository extends JpaRepository<WarehouseReturn, Long>,
        JpaSpecificationExecutor<WarehouseReturn> {

    // The list is paged through JpaSpecificationExecutor (see
    // WarehouseReturnServiceImpl.warehouseReturnListSpec), which selects only
    // the returns of one page. Lines are a collection, so they cannot be
    // fetch-joined into a paged query; this loads them for that page's IDs in
    // one query: lines, products, batches and packaging, which every row shows.
    @Query("""
        SELECT DISTINCT wr
        FROM WarehouseReturn wr
        LEFT JOIN FETCH wr.warehouseReturnDetails d
        LEFT JOIN FETCH d.product
        LEFT JOIN FETCH d.batch b
        LEFT JOIN FETCH b.packagingDetails pk
        LEFT JOIN FETCH pk.purchaseSmallestUnit
        WHERE wr.warehouseReturnId IN :ids
    """)
    List<WarehouseReturn> findAllByIdInWithDetails(@Param("ids") Collection<Long> ids);

    @Query("""
        SELECT wr
        FROM WarehouseReturn wr
        LEFT JOIN FETCH wr.warehouseReturnDetails d
        LEFT JOIN FETCH d.product
        LEFT JOIN FETCH d.batch b
        LEFT JOIN FETCH b.packagingDetails pk
        LEFT JOIN FETCH pk.purchaseSmallestUnit
        WHERE wr.warehouseReturnId = :warehouseReturnId
          AND (wr.isDelete IS NULL OR wr.isDelete = false)
    """)
    Optional<WarehouseReturn> findActiveByIdWithDetails(@Param("warehouseReturnId") Long warehouseReturnId);

    // Incremental stock-return-number sequence, scoped per pharmacy (mirrors
    // PurchaseReturnRepository.findLatestReturnNo).
    @Query("""
        SELECT wr.stockReturnNo
        FROM WarehouseReturn wr
        WHERE wr.stockReturnNo LIKE CONCAT(:prefix, '%')
          AND wr.fromPharmacyId = :pharmacyId
        ORDER BY wr.stockReturnNo DESC
    """)
    List<String> findLatestStockReturnNo(
            @Param("prefix") String prefix,
            @Param("pharmacyId") String pharmacyId,
            Pageable pageable);
}
