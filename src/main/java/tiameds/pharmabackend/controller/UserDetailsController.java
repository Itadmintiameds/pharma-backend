package tiameds.pharmabackend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import tiameds.pharmabackend.dto.AssignPermissionsRequestDto;
import tiameds.pharmabackend.dto.ChangePasswordRequestDto;
import tiameds.pharmabackend.dto.CreateUserRequestDto;
import tiameds.pharmabackend.dto.CreateUserResponseDto;
import tiameds.pharmabackend.dto.CurrentUserPermissionsDto;
import tiameds.pharmabackend.dto.FeaturePermissionsDto;
import tiameds.pharmabackend.dto.UpdateUserRequestDto;
import tiameds.pharmabackend.dto.UserDetailsDto;
import tiameds.pharmabackend.dto.UserFilterOptionsDto;
import tiameds.pharmabackend.dto.UserImageDto;
import tiameds.pharmabackend.dto.UserListFilter;
import tiameds.pharmabackend.dto.UserStatusDto;
import tiameds.pharmabackend.dto.UserSummaryDto;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.PasswordService;
import tiameds.pharmabackend.service.UserDetailsService;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserDetailsController {

    private final UserDetailsService userDetailsService;

    private final PasswordService passwordService;

    @PostMapping("/registration")
    public ResponseEntity<UserDetailsDto> registerUser(
            @RequestBody UserDetailsDto userDetailsDto,
            HttpServletRequest request) {
        System.out.println("CONTROLLER HIT");
        UserDetailsDto response =
                userDetailsService.registerUser(
                        userDetailsDto,
                        resolveClientIp(request));

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Client address for the consent record.
     * <p>
     * Behind a load balancer or CDN, getRemoteAddr() returns the proxy, so the
     * first X-Forwarded-For entry is used when present. That header is
     * client-spoofable unless the proxy overwrites it — treat the value as
     * supporting evidence, not proof.
     */
    private static String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            String first = forwardedFor.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }

        return request.getRemoteAddr();
    }

    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/CREATE')")
    @PostMapping("/create")
    public ResponseEntity<CreateUserResponseDto> createUser(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestBody CreateUserRequestDto request) {

        CreateUserResponseDto response =
                userDetailsService.createUserWithPermissions(
                        currentUser.getUserId(),
                        request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/VIEW')")
    @GetMapping("/all")
    public ResponseEntity<List<UserSummaryDto>> getAllUsers(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        return ResponseEntity.ok(
                userDetailsService.getAllUsers(currentUser.getUserId()));
    }

    // One page of the user list, filtered and sorted on the server. page is
    // zero-based; size is capped at PageResponse.MAX_SIZE. Filters: search,
    // role, location, status, sort (see UserListFilter). /user/all stays as
    // it is for the screens that need every user at once.
    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/VIEW')")
    @GetMapping("/page")
    public ResponseEntity<PageResponse<UserSummaryDto>> getUserPage(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @ModelAttribute UserListFilter filter) {

        return ResponseEntity.ok(
                userDetailsService.getUserPage(currentUser.getUserId(), page, size, filter));
    }

    // Choices for the role and location filters of /user/page.
    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/VIEW')")
    @GetMapping("/filter-options")
    public ResponseEntity<UserFilterOptionsDto> getUserFilterOptions(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        return ResponseEntity.ok(
                userDetailsService.getUserFilterOptions(currentUser.getUserId()));
    }

    // User ids and names of the organization, with their pharmacy ids. Pass
    // pharmacyIds (repeatable) to list only users of those pharmacies.
    @GetMapping("/names")
    public ResponseEntity<?> getUserNames(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) List<String> pharmacyIds) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(
                userDetailsService.getUserNames(currentUser.getUserId(), pharmacyIds));
    }

    // Signed-in user changes their own password. Other sessions are signed out;
    // the one making this call keeps its refresh token.
    @PostMapping("/change-password")
    public ResponseEntity<String> changePassword(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestBody ChangePasswordRequestDto request,
            @CookieValue(name = "refresh_token", required = false) String refreshToken) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(
                passwordService.changePassword(
                        currentUser.getUserId(),
                        request,
                        refreshToken));
    }

    @GetMapping("/me/permissions")
    public ResponseEntity<CurrentUserPermissionsDto> getMyPermissions(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        return ResponseEntity.ok(
                userDetailsService.getCurrentUserPermissions(currentUser.getUserId()));
    }

    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/VIEW')")
    @GetMapping("/{userId}/permissions")
    public ResponseEntity<List<FeaturePermissionsDto>> getUserPermissions(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String userId) {

        return ResponseEntity.ok(
                userDetailsService.getUserPermissions(currentUser.getUserId(), userId));
    }

    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/EDIT')")
    @PutMapping("/{userId}/permissions")
    public ResponseEntity<List<FeaturePermissionsDto>> updateUserPermissions(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String userId,
            @RequestBody AssignPermissionsRequestDto request) {

        return ResponseEntity.ok(
                userDetailsService.updateUserPermissions(
                        currentUser.getUserId(),
                        userId,
                        request));
    }

    @PostMapping(
            value = "/{userId}/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserImageDto> uploadUserImage(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String userId,
            @RequestParam("image") MultipartFile image,
            @RequestParam(value = "partOfCreate", required = false, defaultValue = "false")
            boolean partOfCreate) {

        return ResponseEntity.ok(
                userDetailsService.uploadUserImage(
                        currentUser.getUserId(),
                        userId,
                        image,
                        partOfCreate));
    }

    // Edit an existing user. Email and password are not editable here.
    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/EDIT')")
    @PutMapping("/{userId}")
    public ResponseEntity<UserDetailsDto> updateUser(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String userId,
            @RequestBody UpdateUserRequestDto request) {

        return ResponseEntity.ok(
                userDetailsService.updateUser(
                        currentUser.getUserId(),
                        userId,
                        request));
    }

    @PreAuthorize("@access.has('USER_MANAGEMENT/USER_MANAGEMENT/ACTIVATE_DEACTIVATE')")
    @PatchMapping("/{userId}/status")
    public ResponseEntity<UserStatusDto> updateUserStatus(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String userId,
            @RequestBody UserStatusDto request) {

        return ResponseEntity.ok(
                userDetailsService.updateUserStatus(
                        currentUser.getUserId(),
                        userId,
                        request.getUserStatus()));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserDetailsDto> getUserById(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String userId) {

        return ResponseEntity.ok(
                userDetailsService.getUserById(currentUser.getUserId(), userId));
    }

    @GetMapping("/getById/{userId}")
    public ResponseEntity<UserDetailsDto> getById(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String userId) {

        return ResponseEntity.ok(
                userDetailsService.getById(userId));
    }

//    @DeleteMapping("/delete/{pharmacyRegistrationId}")
//    public ResponseEntity<String> deleteUser(
//            @PathVariable String pharmacyRegistrationId) {
//
//        userDetailsService.deleteUserByPharmacyRegistrationId(pharmacyRegistrationId);
//
//        return ResponseEntity.ok("User deleted successfully.");
//    }

    @GetMapping("/check-email")
    public ResponseEntity<Boolean> checkEmailExists(@RequestParam String email) {
        boolean exists = userDetailsService.checkEmailExists(email);
        return ResponseEntity.ok(exists);
    }


    @GetMapping("/checkEmployeeId")
    public ResponseEntity<?> checkEmployeeId(
            @RequestParam String employeeId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        boolean exists = userDetailsService.checkEmployeeIdExists(
                employeeId,
                currentUser.getUser()
        );

        return ResponseEntity.ok(exists);
    }
}