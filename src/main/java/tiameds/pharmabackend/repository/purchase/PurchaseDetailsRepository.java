package tiameds.pharmabackend.repository.purchase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.purchase.PurchaseDetails;

import java.util.List;

@Repository
public interface PurchaseDetailsRepository extends JpaRepository<PurchaseDetails, Long> {

    // Lines of the purchase that fulfilled a Stock Indent, with the product,
    // batch and packaging (and its smallest unit) the allocation screen shows.
    @Query("""
        SELECT pd
        FROM PurchaseDetails pd
        JOIN FETCH pd.purchase p
        JOIN FETCH pd.product
        LEFT JOIN FETCH pd.batch b
        LEFT JOIN FETCH b.packagingDetails bpk
        LEFT JOIN FETCH bpk.purchaseSmallestUnit
        LEFT JOIN FETCH pd.packaging pk
        LEFT JOIN FETCH pk.purchaseSmallestUnit
        WHERE p.stockIndentId = :stockIndentId
        ORDER BY pd.purchaseDetailsId
    """)
    List<PurchaseDetails> findByStockIndentIdWithProductGraph(@Param("stockIndentId") Long stockIndentId);
}
