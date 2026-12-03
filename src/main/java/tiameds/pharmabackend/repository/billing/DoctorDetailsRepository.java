package tiameds.pharmabackend.repository.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import tiameds.pharmabackend.entity.billing.DoctorDetails;

import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorDetailsRepository
        extends JpaRepository<DoctorDetails, Long>, JpaSpecificationExecutor<DoctorDetails> {

    Optional<DoctorDetails> findByDoctorIdAndPharmacyId(
            Long doctorId,
            String pharmacyId);

    // Doctors of several pharmacies at once (report doctor dropdown).
    List<DoctorDetails> findByPharmacyIdIn(java.util.Collection<String> pharmacyIds);
}
