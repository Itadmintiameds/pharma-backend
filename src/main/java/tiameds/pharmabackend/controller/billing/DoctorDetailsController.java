package tiameds.pharmabackend.controller.billing;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tiameds.pharmabackend.dto.billing.DoctorDetailsDto;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.billing.DoctorDetailsService;

@RestController
@RequestMapping("/doctor")
@RequiredArgsConstructor
public class DoctorDetailsController {

    private final DoctorDetailsService doctorDetailsService;

    @PostMapping("/create")
    public ResponseEntity<?> createDoctor(
            @RequestBody DoctorDetailsDto doctorDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        DoctorDetailsDto response = doctorDetailsService.createDoctor(
                doctorDto,
                currentUser.getUser());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    // One page of the pharmacy's doctors by name. page is zero-based; size
    // defaults to 20, max 100. search ignores case, spaces and punctuation.
    @GetMapping("/allDoctor")
    public ResponseEntity<?> getAllDoctors(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(
                doctorDetailsService.getAllDoctors(currentUser.getUser(), page, size, search));
    }


    @GetMapping("/getById/{doctorId}")
    public ResponseEntity<?> getDoctorById(
            @PathVariable Long doctorId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        DoctorDetailsDto doctor = doctorDetailsService.getDoctorById(
                doctorId,
                currentUser.getUser());

        return ResponseEntity.ok(doctor);
    }
}
