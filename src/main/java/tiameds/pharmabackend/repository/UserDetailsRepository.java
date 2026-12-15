package tiameds.pharmabackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserDetailsRepository extends JpaRepository<UserDetails, String>,
        JpaSpecificationExecutor<UserDetails> {

    Optional<UserDetails> findByUserEmail(String email);

    boolean existsByUserEmail(String userEmail);

    @Query("""
            SELECT u
            FROM UserDetails u
            LEFT JOIN FETCH u.organization
            WHERE u.userId = :userId
            """)
    Optional<UserDetails> findByUserIdWithOrganization(@Param("userId") String userId);

    @Query("""
            SELECT DISTINCT u
            FROM UserDetails u
            LEFT JOIN FETCH u.pharmacies
            LEFT JOIN FETCH u.warehouses
            WHERE u.organization.organizationId = :organizationId
            """)
    List<UserDetails> findAllByOrganizationIdWithPharmacies(
            @Param("organizationId") Long organizationId);

    // The given users with their pharmacies and warehouses: the second step of
    // the paged user list, after the page of ids has been picked (collections
    // can't be fetch-joined into a paged query).
    @Query("""
            SELECT DISTINCT u
            FROM UserDetails u
            LEFT JOIN FETCH u.pharmacies
            LEFT JOIN FETCH u.warehouses
            WHERE u.userId IN :userIds
            """)
    List<UserDetails> findAllByUserIdInWithPharmacies(@Param("userIds") List<String> userIds);

    // One row per role and pharmacy city in use by the organization's users;
    // pharmacyCity is null for a user with no pharmacy. Feeds the role and
    // location filters of the user list.
    @Query("""
            SELECT DISTINCT r.roleName AS roleName, p.pharmacyCity AS pharmacyCity
            FROM UserDetails u
            JOIN u.role r
            LEFT JOIN u.pharmacies p
            WHERE u.organization.organizationId = :organizationId
            """)
    List<UserRoleCityRow> findRoleCitiesByOrganizationId(
            @Param("organizationId") Long organizationId);

    interface UserRoleCityRow {
        String getRoleName();
        String getPharmacyCity();
    }


    // One row per user and pharmacy; pharmacyId is null for a user with none.
    @Query("""
            SELECT u.userId AS userId, u.fullName AS userName, p.pharmacyId AS pharmacyId
            FROM UserDetails u
            LEFT JOIN u.pharmacies p
            WHERE u.organization.organizationId = :organizationId
            ORDER BY u.fullName, u.userId, p.pharmacyId
            """)
    List<UserPharmacyRow> findUserPharmaciesByOrganizationId(
            @Param("organizationId") Long organizationId);

    // Same, limited to users mapped to any of the given pharmacies, and to
    // those pharmacies.
    @Query("""
            SELECT u.userId AS userId, u.fullName AS userName, p.pharmacyId AS pharmacyId
            FROM UserDetails u
            JOIN u.pharmacies p
            WHERE u.organization.organizationId = :organizationId
              AND p.pharmacyId IN :pharmacyIds
            ORDER BY u.fullName, u.userId, p.pharmacyId
            """)
    List<UserPharmacyRow> findUserPharmaciesByOrganizationIdAndPharmacyIds(
            @Param("organizationId") Long organizationId,
            @Param("pharmacyIds") List<String> pharmacyIds);

    interface UserPharmacyRow {
        String getUserId();
        String getUserName();
        String getPharmacyId();
    }


    @Query("""
    SELECT COUNT(u) > 0
    FROM UserDetails u
    JOIN u.pharmacies p
    WHERE p.pharmacyId = :pharmacyId
      AND u.employeeId = :employeeId
""")
    boolean existsByEmployeeIdAndPharmacyId(
            @Param("employeeId") String employeeId,
            @Param("pharmacyId") String pharmacyId
    );

    // Employee ids are unique per organization (a user can access multiple
    // pharmacies under the same organization), so scope the check to the org.
    @Query("""
    SELECT COUNT(u) > 0
    FROM UserDetails u
    WHERE u.organization.organizationId = :organizationId
      AND u.employeeId = :employeeId
""")
    boolean existsByEmployeeIdAndOrganizationId(
            @Param("employeeId") String employeeId,
            @Param("organizationId") Long organizationId
    );

    // OLD: single warehouse per user.
    // @Query("""
    //         SELECT u.warehouse.warehouseId
    //         FROM UserDetails u
    //         WHERE u.userId = :userId
    //         """)
    // Optional<String> findWarehouseIdByUserId(@Param("userId") String userId);

    // All warehouse ids the user is mapped to (many-to-many).
    @Query("""
            SELECT w.warehouseId
            FROM UserDetails u
            JOIN u.warehouses w
            WHERE u.userId = :userId
            """)
    List<String> findWarehouseIdsByUserId(@Param("userId") String userId);

    // Whether the given user is mapped to the given warehouse.
    // Mirrors PharmacyDetailsRepository.existsUserPharmacy.
    @Query("""
            SELECT COUNT(w) > 0
            FROM UserDetails u
            JOIN u.warehouses w
            WHERE w.warehouseId = :warehouseId
              AND u.userId = :userId
            """)
    boolean existsUserWarehouse(
            @Param("warehouseId") String warehouseId,
            @Param("userId") String userId);
}
