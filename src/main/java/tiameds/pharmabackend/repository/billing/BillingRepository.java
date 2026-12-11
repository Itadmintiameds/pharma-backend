package tiameds.pharmabackend.repository.billing;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.billing.Billing;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingRepository extends JpaRepository<Billing, Long>, JpaSpecificationExecutor<Billing> {

    List<Billing> findByPharmacy_PharmacyIdAndCustomer_CustomerPhoneNoOrderByBillingIdDesc(
            String pharmacyId,
            String customerPhoneNo);

    Optional<Billing> findByBillingIdAndPharmacy_PharmacyId(Long billingId, String pharmacyId);

    // Bill numbers run as their own sequence per pharmacy, so each pharmacy gets
    // BILL-<year>-00001 onwards independently of the others.
    @Query("""
        SELECT b.billNo
        FROM Billing b
        WHERE b.billNo LIKE CONCAT(:prefix, '%')
          AND b.pharmacy.pharmacyId = :pharmacyId
        ORDER BY b.billNo DESC
    """)
    List<String> findLatestBillNo(
            @Param("prefix") String prefix,
            @Param("pharmacyId") String pharmacyId,
            Pageable pageable
    );

    Optional<Billing> findByBillNoAndPharmacy_PharmacyId(String billNo, String pharmacyId);

    // Daily payable totals for the dashboard's rolling 30-day sales chart.
    // Payable uses the rounded settlement amount when present, matching billing screens.
    @Query(value = """
        SELECT CAST(b.created_at AS date), COUNT(*),
               SUM(COALESCE(b.total_net_amount_after_round_off, b.total_net_amount, 0))
        FROM pharma_billing b
        WHERE b.pharmacy_id = :pharmacyId
          AND b.created_at >= :fromDate
          AND b.created_at < :toDate
        GROUP BY CAST(b.created_at AS date)
        ORDER BY CAST(b.created_at AS date)
        """, nativeQuery = true)
    List<Object[]> getDashboardDailySales(
            @Param("pharmacyId") String pharmacyId,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate);

    @Query("""
        SELECT b.paymentType, COUNT(b)
        FROM Billing b
        WHERE b.pharmacy.pharmacyId = :pharmacyId
        GROUP BY b.paymentType
        """)
    List<Object[]> countDashboardBillsByPaymentType(@Param("pharmacyId") String pharmacyId);

    @Query("""
        SELECT b.customerType, COUNT(b)
        FROM Billing b
        WHERE b.pharmacy.pharmacyId = :pharmacyId
          AND b.customerType IS NOT NULL
        GROUP BY b.customerType
        """)
    List<Object[]> countDashboardBillsByCustomerType(@Param("pharmacyId") String pharmacyId);

    @Query("""
        SELECT COUNT(b)
        FROM Billing b
        WHERE b.pharmacy.pharmacyId = :pharmacyId
          AND b.paymentType IN (tiameds.pharmabackend.enums.PaymentType.PARTIAL,
                                tiameds.pharmabackend.enums.PaymentType.UNPAID)
        """)
    long countDashboardPendingBills(@Param("pharmacyId") String pharmacyId);

    // Locks the bill row until the transaction commits, so two sales returns
    // against the same bill cannot both read the same already-returned
    // quantities and together return more than was sold.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b
        FROM Billing b
        WHERE b.billingId = :billingId
          AND b.pharmacy.pharmacyId = :pharmacyId
    """)
    Optional<Billing> findForUpdate(
            @Param("billingId") Long billingId,
            @Param("pharmacyId") String pharmacyId);
}
