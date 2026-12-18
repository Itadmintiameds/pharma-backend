package tiameds.pharmabackend.repository.supplier;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tiameds.pharmabackend.entity.supplier.SupplierPayment;

import java.util.List;
import java.util.Optional;

public interface SupplierPaymentRepository extends JpaRepository<SupplierPayment, Long>,
        JpaSpecificationExecutor<SupplierPayment> {

    // Every payment on the given purchases as [purchaseId, supplierPaymentId,
    // paymentAmount], for the "paid before this payment" figure of one list page.
    @Query("""
        SELECT sp.purchase.purchaseId, sp.supplierPaymentId, sp.paymentAmount
        FROM SupplierPayment sp
        WHERE sp.purchase.purchaseId IN :purchaseIds
    """)
    List<Object[]> findPaymentAmountsByPurchaseIds(
            @Param("purchaseIds") java.util.Collection<Long> purchaseIds);

    // Suppliers with at least one payment at a pharmacy / warehouse, as
    // [supplierId, supplierName], for the supplier payment list's supplier filter.
    @Query("""
        SELECT DISTINCT s.supplierId, s.supplierName
        FROM SupplierPayment sp JOIN sp.supplierMaster s
        WHERE sp.purchase.pharmacyId = :pharmacyId
    """)
    List<Object[]> findPaidSuppliersByPharmacyId(@Param("pharmacyId") String pharmacyId);

    @Query("""
        SELECT DISTINCT s.supplierId, s.supplierName
        FROM SupplierPayment sp JOIN sp.supplierMaster s
        WHERE sp.purchase.warehouseId = :warehouseId
    """)
    List<Object[]> findPaidSuppliersByWarehouseId(@Param("warehouseId") String warehouseId);

    List<SupplierPayment> findByPurchase_PurchaseId(Long purchaseId);

    List<SupplierPayment> findByPurchase_PharmacyId(String pharmacyId);

    List<SupplierPayment> findByPurchase_WarehouseId(String warehouseId);

    Optional<SupplierPayment> findBySupplierPaymentIdAndPurchase_PharmacyId(
            Long supplierPaymentId,
            String pharmacyId);

    Optional<SupplierPayment> findBySupplierPaymentIdAndPurchase_WarehouseId(
            Long supplierPaymentId,
            String warehouseId);

    // Incremental supplier-payment-number sequence, scoped per pharmacy (mirrors
    // StockAdjustmentRepository.findLatestStockAdjustmentNo).
    @Query("""
        SELECT sp.supplierPaymentNo
        FROM SupplierPayment sp
        WHERE sp.supplierPaymentNo LIKE CONCAT(:prefix, '%')
          AND sp.purchase.pharmacyId = :pharmacyId
        ORDER BY sp.supplierPaymentNo DESC
    """)
    List<String> findLatestSupplierPaymentNo(
            @Param("prefix") String prefix,
            @Param("pharmacyId") String pharmacyId,
            Pageable pageable);

    // Same sequence, scoped per warehouse.
    @Query("""
        SELECT sp.supplierPaymentNo
        FROM SupplierPayment sp
        WHERE sp.supplierPaymentNo LIKE CONCAT(:prefix, '%')
          AND sp.purchase.warehouseId = :warehouseId
        ORDER BY sp.supplierPaymentNo DESC
    """)
    List<String> findLatestSupplierPaymentNoByWarehouse(
            @Param("prefix") String prefix,
            @Param("warehouseId") String warehouseId,
            Pageable pageable);

    // Paid amount per purchase, used by the supplier payment KPIs.
    // Each row is [purchaseId, sum of paymentAmount].
    @Query("""
        SELECT sp.purchase.purchaseId, COALESCE(SUM(sp.paymentAmount), 0)
        FROM SupplierPayment sp
        WHERE sp.purchase.pharmacyId = :pharmacyId
        GROUP BY sp.purchase.purchaseId
    """)
    List<Object[]> sumPaymentAmountPerPurchaseByPharmacyId(@Param("pharmacyId") String pharmacyId);

    @Query("""
        SELECT sp.purchase.purchaseId, COALESCE(SUM(sp.paymentAmount), 0)
        FROM SupplierPayment sp
        WHERE sp.purchase.warehouseId = :warehouseId
        GROUP BY sp.purchase.purchaseId
    """)
    List<Object[]> sumPaymentAmountPerPurchaseByWarehouseId(@Param("warehouseId") String warehouseId);

    // [purchaseId, total paid] for the given purchases, for the computed
    // outstanding on the purchase / purchase return screens.
    @Query("""
        SELECT sp.purchase.purchaseId, COALESCE(SUM(sp.paymentAmount), 0)
        FROM SupplierPayment sp
        WHERE sp.purchase.purchaseId IN :purchaseIds
        GROUP BY sp.purchase.purchaseId
    """)
    List<Object[]> sumPaymentAmountPerPurchaseIds(@Param("purchaseIds") java.util.Collection<Long> purchaseIds);
}
