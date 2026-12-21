package tiameds.pharmabackend.repository.purchase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.purchase.PurchaseReturnDetails;
import tiameds.pharmabackend.enums.PurchaseReturnStatus;

import java.util.Collection;
import java.util.List;

@Repository
public interface PurchaseReturnDetailsRepository extends JpaRepository<PurchaseReturnDetails, Long> {

    /**
     * Every line that actually counts as returned against a purchase.
     *
     * <p>Two filters carry the meaning: only returns in the given status (the
     * caller passes CONFIRMED, since a draft has not sent anything back), and
     * only the latest revision of each line — a superseded revision is history,
     * not a quantity. Rows written before revisioning have a null flag and count
     * as current.
     */
    @Query("""
        SELECT prd
        FROM PurchaseReturnDetails prd
        WHERE prd.purchaseReturn.purchase.purchaseId = :purchaseId
          AND prd.purchaseReturn.status = :status
          AND (prd.isActive IS NULL OR prd.isActive = true)
    """)
    List<PurchaseReturnDetails> findCountableLines(
            @Param("purchaseId") Long purchaseId,
            @Param("status") PurchaseReturnStatus status);

    /**
     * Quantities already returned on the given purchases, per purchase, product
     * and batch: [purchaseId, productId, batchId, returned qty, returned free qty].
     *
     * <p>Counted the way the purchase return picker counts them: every return of
     * the caller's location except a deleted draft, whatever its status, and
     * only the current revision of each line. This is not the rule behind the
     * stored Purchase.returnStatus (confirmed returns only); see
     * PurchaseServiceImpl.returnStatusPredicate.
     */
    @Query("""
        SELECT pr.purchase.purchaseId,
               p.productId,
               b.batchId,
               SUM(COALESCE(prd.purchaseReturnQuantity, 0)),
               SUM(COALESCE(prd.freeReturnQuantity, 0))
        FROM PurchaseReturnDetails prd
        JOIN prd.purchaseReturn pr
        LEFT JOIN prd.product p
        LEFT JOIN prd.batch b
        WHERE pr.purchase.purchaseId IN :purchaseIds
          AND ((:warehouse = true AND pr.warehouseId = :locationId)
               OR (:warehouse = false AND pr.pharmacyId = :locationId))
          AND (pr.isDraftDeleted IS NULL OR pr.isDraftDeleted = false)
          AND (prd.isActive IS NULL OR prd.isActive = true)
        GROUP BY pr.purchase.purchaseId, p.productId, b.batchId
    """)
    List<Object[]> sumReturnedByPurchaseProductAndBatch(
            @Param("purchaseIds") Collection<Long> purchaseIds,
            @Param("warehouse") boolean warehouse,
            @Param("locationId") String locationId);
}
