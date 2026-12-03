package tiameds.pharmabackend.service.billing;

import tiameds.pharmabackend.dto.billing.DoctorDetailsDto;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.entity.UserDetails;

public interface DoctorDetailsService {

    DoctorDetailsDto createDoctor(DoctorDetailsDto doctorDto, UserDetails user);

    // By name. search matches the doctor name, ignoring case, spaces and punctuation.
    PageResponse<DoctorDetailsDto> getAllDoctors(UserDetails user, int page, int size, String search);

    DoctorDetailsDto getDoctorById(Long doctorId, UserDetails user);
}
