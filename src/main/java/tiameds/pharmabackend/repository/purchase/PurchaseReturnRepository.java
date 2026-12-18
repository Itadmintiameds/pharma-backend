package tiameds.pharmabackend.repository.purchase;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.purchase.PurchaseReturn;
import tiameds.pharmabackend.enums.PurchaseReturnStatus;

import java.util.Collection;
import java.util.List;

@Repository
public interface PurchaseReturnRepository extends JpaRepository <PurchaseReturn, Long>,
        JpaSpecificationExecutor<PurchaseReturn> {

    // Second step of the paged list (/purchase-return/page): lines, with their
    // product and batch, for one page's returns. A collection can't be
    // fetch-joined into the paged query itself without paging in memory.
    @Query("""
        SELECT DISTINCT pr
        FROM PurchaseReturn pr
        LEFT JOIN FETCH pr.purchaseReturnDetails d
        LEFT JOIN FETCH d.product
        LEFT JOIN FETCH d.batch
        WHERE pr.purchaseReturnId IN :ids
    """)
    List<PurchaseReturn> findAllByIdInWithDetails(@Param("ids") Collection<Long> ids);

    // Supplier and invoice are shown on every row of the return list, so they
    // are fetched with the return instead of one lazy load per row.
    @Query("""
        SELECT pr
        FROM PurchaseReturn pr
        LEFT JOIN FETCH pr.purchase p
        LEFT JOIN FETCH p.supplier
        WHERE pr.pharmacyId = :pharmacyId
        ORDER BY pr.purchaseReturnId DESC
    """)
    List<PurchaseReturn> findByPharmacyId(@Param("pharmacyId") String pharmacyId);

    @Query("""
        SELECT pr
        FROM PurchaseReturn pr
        LEFT JOIN FETCH pr.purchase p
        LEFT JOIN FETCH p.supplier
        WHERE pr.warehouseId = :warehouseId
        ORDER BY pr.purchaseReturnId DESC
    """)
    List<PurchaseReturn> findByWarehouseId(@Param("warehouseId") String warehouseId);

    // Incremental return-number sequence, scoped per pharmacy (mirrors
    // PurchaseRepository.findLatestGrn for GRN numbers).
    @Query("""
        SELECT pr.returnNo
        FROM PurchaseReturn pr
        WHERE pr.returnNo LIKE CONCAT(:prefix, '%')
          AND pr.pharmacyId = :pharmacyId
        ORDER BY pr.returnNo DESC
    """)
    List<String> findLatestReturnNo(
            @Param("prefix") String prefix,
            @Param("pharmacyId") String pharmacyId,
            Pageable pageable);

    // Same sequence, scoped per warehouse (mirrors findLatestGrnByWarehouse).
    @Query("""
        SELECT pr.returnNo
        FROM PurchaseReturn pr
        WHERE pr.returnNo LIKE CONCAT(:prefix, '%')
          AND pr.warehouseId = :warehouseId
        ORDER BY pr.returnNo DESC
    """)
    List<String> findLatestReturnNoByWarehouse(
            @Param("prefix") String prefix,
            @Param("warehouseId") String warehouseId,
            Pageable pageable);

    // Returned amount per purchase for the given status, used by the supplier
    // payment KPIs. Each row is [purchaseId, sum of totalNetAmount].
    @Query("""
        SELECT pr.purchase.purchaseId, COALESCE(SUM(pr.totalNetAmount), 0)
        FROM PurchaseReturn pr
        WHERE pr.pharmacyId = :pharmacyId
          AND pr.status = :status
        GROUP BY pr.purchase.purchaseId
    """)
    List<Object[]> sumReturnAmountPerPurchaseByPharmacyId(
            @Param("pharmacyId") String pharmacyId,
            @Param("status") PurchaseReturnStatus status);

    @Query("""
        SELECT pr.purchase.purchaseId, COALESCE(SUM(pr.totalNetAmount), 0)
        FROM PurchaseReturn pr
        WHERE pr.warehouseId = :warehouseId
          AND pr.status = :status
        GROUP BY pr.purchase.purchaseId
    """)
    List<Object[]> sumReturnAmountPerPurchaseByWarehouseId(
            @Param("warehouseId") String warehouseId,
            @Param("status") PurchaseReturnStatus status);

    // [purchaseId, total returned] for the given purchases and status, for the
    // computed outstanding on the purchase / purchase return screens.
    @Query("""
        SELECT pr.purchase.purchaseId, COALESCE(SUM(pr.totalNetAmount), 0)
        FROM PurchaseReturn pr
        WHERE pr.purchase.purchaseId IN :purchaseIds
          AND pr.status = :status
        GROUP BY pr.purchase.purchaseId
    """)
    List<Object[]> sumReturnAmountPerPurchaseIds(
            @Param("purchaseIds") java.util.Collection<Long> purchaseIds,
            @Param("status") PurchaseReturnStatus status);
}
