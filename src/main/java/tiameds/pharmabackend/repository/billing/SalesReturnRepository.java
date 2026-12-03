package tiameds.pharmabackend.repository.billing;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.billing.SalesReturn;
import tiameds.pharmabackend.enums.SalesReturnStatus;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SalesReturnRepository extends JpaRepository<SalesReturn, Long>, JpaSpecificationExecutor<SalesReturn> {

    Optional<SalesReturn> findBySalesReturnIdAndPharmacyId(Long salesReturnId, String pharmacyId);

    // Returns shown on the bill GET endpoints, oldest first.
    List<SalesReturn> findAllByBilling_BillingIdOrderBySalesReturnIdAsc(Long billingId);

    // Same, for the bills of one list page at once.
    List<SalesReturn> findAllByBilling_BillingIdInOrderBySalesReturnIdAsc(Collection<Long> billingIds);

    long countByPharmacyIdAndSalesReturnStatus(String pharmacyId, SalesReturnStatus status);

    @Query("""
        SELECT COALESCE(SUM(sr.totalNetAmount), 0)
        FROM SalesReturn sr
        WHERE sr.pharmacyId = :pharmacyId
          AND sr.salesReturnStatus = :status
    """)
    BigDecimal sumTotalNetAmount(
            @Param("pharmacyId") String pharmacyId,
            @Param("status") SalesReturnStatus status);

    // Sales return numbers run as their own sequence per pharmacy, so each
    // pharmacy gets SLR-<year>-00001 onwards independently of the others.
    @Query("""
        SELECT sr.salesReturnNo
        FROM SalesReturn sr
        WHERE sr.salesReturnNo LIKE CONCAT(:prefix, '%')
          AND sr.pharmacyId = :pharmacyId
        ORDER BY sr.salesReturnNo DESC
    """)
    List<String> findLatestSalesReturnNo(
            @Param("prefix") String prefix,
            @Param("pharmacyId") String pharmacyId,
            Pageable pageable);
}
