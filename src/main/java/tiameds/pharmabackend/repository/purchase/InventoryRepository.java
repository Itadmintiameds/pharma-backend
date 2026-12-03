package tiameds.pharmabackend.repository.purchase;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.product.BatchDetails;
import tiameds.pharmabackend.entity.product.PackagingDetails;
import tiameds.pharmabackend.entity.product.ProductDetails;
import tiameds.pharmabackend.entity.purchase.Inventory;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryRepository extends JpaRepository <Inventory, Long> {

    Optional<Inventory> findByProductAndPackagingAndBatch(
            ProductDetails product,
            PackagingDetails packaging,
            BatchDetails batch
    );

    // Pharmacy-scoped variant, used when stock is issued out (billing).
    // PESSIMISTIC_WRITE issues SELECT ... FOR UPDATE and holds the row until the
    // transaction commits, so two concurrent bills cannot both read the same
    // stock level, both pass the sufficiency check, and drive the stock negative.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Inventory> findByPharmacy_PharmacyIdAndProductAndPackagingAndBatch(
            String pharmacyId,
            ProductDetails product,
            PackagingDetails packaging,
            BatchDetails batch
    );

    // all stock rows for a pharmacy (used for the products stock summary)
    List<Inventory> findByPharmacy_PharmacyId(String pharmacyId);

    // stock rows of a set of products in one pharmacy, with their batch (the
    // products of one stock-summary page)
    @Query("""
        SELECT i
        FROM Inventory i
        LEFT JOIN FETCH i.batch
        WHERE i.pharmacy.pharmacyId = :pharmacyId
          AND i.product.productId IN :productIds
    """)
    List<Inventory> findStockForProducts(
            @Param("pharmacyId") String pharmacyId,
            @Param("productIds") Collection<String> productIds);

    // all stock rows for a single product (used for the product details view)
    List<Inventory> findByProduct_ProductId(String productId);

    // pharmacy-scoped stock rows for one product (product details at a pharmacy).
    // Mirrors WarehouseInventoryRepository.findByWarehouse_WarehouseIdAndProduct_ProductId
    // so a pharmacy only sees its own stock, not other pharmacies' rows for the shared product.
    List<Inventory> findByPharmacy_PharmacyIdAndProduct_ProductId(String pharmacyId, String productId);

    // stock rows of one batch within a pharmacy (used for the batch lookup)
    List<Inventory> findByPharmacy_PharmacyIdAndBatch_BatchId(String pharmacyId, String batchId);

    // Current stock for a set of batches in one pharmacy, as [batchId, totalStock]
    // rows. Summed because a batch can hold one row per packaging. Used to show
    // available stock on purchase lines without a lookup per line.
    @Query("""
        SELECT i.batch.batchId, SUM(i.totalStock)
        FROM Inventory i
        WHERE i.pharmacy.pharmacyId = :pharmacyId
          AND i.batch.batchId IN :batchIds
        GROUP BY i.batch.batchId
    """)
    List<Object[]> sumStockByBatchIds(
            @Param("pharmacyId") String pharmacyId,
            @Param("batchIds") Collection<String> batchIds);
}
