package tiameds.pharmabackend.repository.supplier;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.supplier.SupplierMaster;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupplierMasterRepository extends JpaRepository<SupplierMaster, Long>,
        JpaSpecificationExecutor<SupplierMaster> {

    // Distinct states of a pharmacy's / warehouse's suppliers, for the supplier
    // list's state filter (GET /supplier/filter-options).
    @Query("SELECT DISTINCT s.state FROM SupplierMaster s WHERE s.pharmacyId = :pharmacyId")
    List<String> findDistinctStatesByPharmacyId(@Param("pharmacyId") String pharmacyId);

    @Query("SELECT DISTINCT s.state FROM SupplierMaster s WHERE s.warehouseId = :warehouseId")
    List<String> findDistinctStatesByWarehouseId(@Param("warehouseId") String warehouseId);

    List<SupplierMaster> findByPharmacyId(String pharmacyId);

    Optional<SupplierMaster> findBySupplierIdAndPharmacyId(
            Long supplierId,
            String pharmacyId);

    List<SupplierMaster> findByWarehouseId(String warehouseId);

    Optional<SupplierMaster> findBySupplierIdAndWarehouseId(
            Long supplierId,
            String warehouseId);

    // Other suppliers of the pharmacy sharing any of the given GST / DL / PAN / FSSAI
    // numbers (compared trimmed and case-insensitive). Values must be passed trimmed
    // and upper-cased; a null value matches nothing. excludeSupplierId skips the
    // supplier being edited (pass -1 on create).
    @Query("""
        SELECT s
        FROM SupplierMaster s
        WHERE s.pharmacyId = :pharmacyId
          AND s.supplierId <> :excludeSupplierId
          AND (UPPER(TRIM(s.gstinNo)) = :gstinNo
               OR UPPER(TRIM(s.dlno)) = :dlno
               OR UPPER(TRIM(s.panNo)) = :panNo
               OR UPPER(TRIM(s.fssaiNo)) = :fssaiNo)
    """)
    List<SupplierMaster> findDuplicatesInPharmacy(
            @Param("pharmacyId") String pharmacyId,
            @Param("excludeSupplierId") Long excludeSupplierId,
            @Param("gstinNo") String gstinNo,
            @Param("dlno") String dlno,
            @Param("panNo") String panNo,
            @Param("fssaiNo") String fssaiNo);

    // Same check, scoped per warehouse.
    @Query("""
        SELECT s
        FROM SupplierMaster s
        WHERE s.warehouseId = :warehouseId
          AND s.supplierId <> :excludeSupplierId
          AND (UPPER(TRIM(s.gstinNo)) = :gstinNo
               OR UPPER(TRIM(s.dlno)) = :dlno
               OR UPPER(TRIM(s.panNo)) = :panNo
               OR UPPER(TRIM(s.fssaiNo)) = :fssaiNo)
    """)
    List<SupplierMaster> findDuplicatesInWarehouse(
            @Param("warehouseId") String warehouseId,
            @Param("excludeSupplierId") Long excludeSupplierId,
            @Param("gstinNo") String gstinNo,
            @Param("dlno") String dlno,
            @Param("panNo") String panNo,
            @Param("fssaiNo") String fssaiNo);

    // Whether any supplier of the organization (at any of its pharmacies or
    // warehouses) has this GSTIN. gstinNo must be passed trimmed and upper-cased.
    @Query("""
        SELECT COUNT(s) > 0
        FROM SupplierMaster s
        WHERE UPPER(TRIM(s.gstinNo)) = :gstinNo
          AND (s.pharmacyId IN (
                   SELECT p.pharmacyId FROM PharmacyDetails p
                   WHERE p.organization.organizationId = :organizationId)
               OR s.warehouseId IN (
                   SELECT w.warehouseId FROM Warehouse w
                   WHERE w.organization.organizationId = :organizationId))
    """)
    boolean existsGstinInOrganization(
            @Param("gstinNo") String gstinNo,
            @Param("organizationId") Long organizationId);
}
