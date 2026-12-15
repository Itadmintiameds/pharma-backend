package tiameds.pharmabackend.service.impl;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tiameds.pharmabackend.audit.UserAuditRecorder;
import tiameds.pharmabackend.context.CurrentPharmacyContext;
import tiameds.pharmabackend.enums.UserAuditAction;
import tiameds.pharmabackend.dto.AssignPermissionsRequestDto;
import tiameds.pharmabackend.dto.CreateUserRequestDto;
import tiameds.pharmabackend.dto.CreateUserResponseDto;
import tiameds.pharmabackend.dto.CurrentUserPermissionsDto;
import tiameds.pharmabackend.dto.FeaturePermissionsDto;
import tiameds.pharmabackend.dto.UpdateUserRequestDto;
import tiameds.pharmabackend.dto.UserDetailsDto;
import tiameds.pharmabackend.dto.UserFilterOptionsDto;
import tiameds.pharmabackend.dto.UserImageDto;
import tiameds.pharmabackend.dto.UserListFilter;
import tiameds.pharmabackend.dto.UserPharmacyNameDto;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.UserStatusDto;
import tiameds.pharmabackend.dto.UserSummaryDto;
import tiameds.pharmabackend.entity.PharmaFeature;
import tiameds.pharmabackend.entity.PharmaPermission;
import tiameds.pharmabackend.entity.PharmaRoles;
import tiameds.pharmabackend.entity.PharmacyDetails;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.entity.UserFeaturePermission;
import tiameds.pharmabackend.entity.warehouse.Warehouse;
import tiameds.pharmabackend.mapper.UserDetailsMapper;
import tiameds.pharmabackend.repository.PharmaFeatureRepository;
import tiameds.pharmabackend.repository.PharmaPermissionRepository;
import tiameds.pharmabackend.repository.PharmaRolesRepository;
import tiameds.pharmabackend.repository.PharmacyDetailsRepository;
import tiameds.pharmabackend.repository.UserDetailsRepository;
import tiameds.pharmabackend.repository.UserFeaturePermissionRepository;
import tiameds.pharmabackend.repository.support.FuzzySearch;
import tiameds.pharmabackend.repository.warehouse.WarehouseRepository;
import tiameds.pharmabackend.security.PermissionCodeFormatter;
import tiameds.pharmabackend.service.S3Service;
import tiameds.pharmabackend.service.TermsPolicyService;
import tiameds.pharmabackend.service.UserDetailsService;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserDetailsRepository userDetailsRepository;
    private final PharmaRolesRepository pharmaRolesRepository;
    private final PharmaFeatureRepository pharmaFeatureRepository;
    private final PharmaPermissionRepository pharmaPermissionRepository;
    private final UserFeaturePermissionRepository userFeaturePermissionRepository;
    private final PharmacyDetailsRepository pharmacyDetailsRepository;
    private final WarehouseRepository warehouseRepository;
    private final UserDetailsMapper userDetailsMapper;
    private final PasswordEncoder passwordEncoder;
    private final S3Service s3Service;
    private final CurrentPharmacyContext pharmacyContext;
    private final UserAuditRecorder userAuditRecorder;
    private final UserIdGeneratorService userIdGeneratorService;
    private final TermsPolicyService termsPolicyService;

    private static final DateTimeFormatter IMAGE_TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    // "SUPER ADMIN" reduced to lower-case letters; see lettersOnly.
    private static final String SUPER_ADMIN_LETTERS = "superadmin";

    private static final String INACTIVE_STATUS = "Inactive";

//    @Override
//    public UserDetailsDto registerUser(UserDetailsDto userDetailsDto) {
//        Long roleId = 1L;
//
//        if (userDetailsDto.getPharmaRolesDto() != null
//                && userDetailsDto.getPharmaRolesDto().getRoleId() != null) {
//            roleId = userDetailsDto.getPharmaRolesDto().getRoleId();
//        }
//
//        PharmaRoles role = pharmaRolesRepository
//                .findById(roleId)
//                .orElseThrow(() -> new RuntimeException("Role not found"));
//
//        UserDetails user = userDetailsMapper.toEntity(userDetailsDto, role);
//
//        user.setPassword(passwordEncoder.encode(userDetailsDto.getPassword()));
//
//        user.setCreatedAt(LocalDateTime.now());
//        user.setIsRejected(Boolean.FALSE);
//        user.setUserStatus("Active");
//
//        UserDetails savedUser = userDetailsRepository.save(user);
//
//        return userDetailsMapper.toDto(savedUser);
//    }


    @Override
    public UserDetailsDto registerUser(UserDetailsDto userDetailsDto, String ipAddress) {

        Long roleId = 1L;

        if (userDetailsDto.getPharmaRolesDto() != null
                && userDetailsDto.getPharmaRolesDto().getRoleId() != null) {

            roleId = userDetailsDto.getPharmaRolesDto().getRoleId();
        }

        PharmaRoles role = pharmaRolesRepository
                .findById(roleId)
                .orElseThrow(() -> new RuntimeException("Role not found"));

        UserDetails user =
                userDetailsMapper.toEntity(userDetailsDto, role);

        // Generate user ID from backend
        user.setUserId(userIdGeneratorService.generateUserId());

        user.setPassword(
                passwordEncoder.encode(userDetailsDto.getPassword())
        );

        user.setCreatedAt(LocalDateTime.now());
        user.setIsRejected(Boolean.FALSE);
        user.setUserStatus("Active");

        UserDetails savedUser =
                userDetailsRepository.save(user);

        // Records consent against the live policy version. organization_id stays
        // null here and is backfilled once the organization is created.
        termsPolicyService.recordRegistrationAcceptance(
                savedUser,
                userDetailsDto.getAcceptedTerms(),
                ipAddress);

        return userDetailsMapper.toDto(savedUser);
    }

//    @Override
//    public CreateUserResponseDto createUserWithPermissions(
//            Long currentUserId,
//            CreateUserRequestDto request) {
//
//        if (request.getUser() == null) {
//            throw new RuntimeException("User details are required");
//        }
//
//        UserDetails currentUser = userDetailsRepository
//                .findByUserIdWithOrganization(currentUserId)
//                .orElseThrow(() ->
//                        new RuntimeException("User not found with id : " + currentUserId));
//
//        if (currentUser.getOrganization() == null) {
//            throw new RuntimeException("User is not associated with any organization");
//        }
//
//        UserDetailsDto userDto = request.getUser();
//
//        if (userDto.getUserEmail() == null || userDto.getUserEmail().isBlank()) {
//            throw new RuntimeException("User email is required");
//        }
//
//        if (userDto.getPassword() == null || userDto.getPassword().isBlank()) {
//            throw new RuntimeException("Password is required");
//        }
//
//        if (userDetailsRepository.existsByUserEmail(userDto.getUserEmail())) {
//            throw new RuntimeException(
//                    "User already exists with email : " + userDto.getUserEmail());
//        }
//
//        if (userDto.getPharmaRolesDto() == null
//                || userDto.getPharmaRolesDto().getRoleId() == null) {
//            throw new RuntimeException("Role is required");
//        }
//
//        Long roleId = userDto.getPharmaRolesDto().getRoleId();
//
//        PharmaRoles role = pharmaRolesRepository
//                .findById(roleId)
//                .orElseThrow(() ->
//                        new RuntimeException("Role not found with id : " + roleId));
//
//        UserDetails user = userDetailsMapper.toEntity(userDto, role);
//
//        user.setUserId(null);
//        user.setPassword(passwordEncoder.encode(userDto.getPassword()));
//        user.setOrganization(currentUser.getOrganization());
//        user.setCreatedAt(LocalDateTime.now());
//        user.setIsRejected(Boolean.FALSE);
//        user.setUserStatus("Active");
//
//        attachPharmacies(
//                user,
//                request.getPharmacyIds(),
//                currentUser.getOrganization().getOrganizationId());
//
//        List<FeaturePermissionsDto> grantedPermissions =
//                attachPermissions(user, request.getPermissions());
//
//        UserDetails savedUser = userDetailsRepository.save(user);
//
//        return new CreateUserResponseDto(
//                userDetailsMapper.toDto(savedUser),
//                grantedPermissions);
//    }


    @Override
    public CreateUserResponseDto createUserWithPermissions(
            String currentUserId,
            CreateUserRequestDto request) {

        if (request.getUser() == null) {
            throw new RuntimeException("User details are required");
        }

        UserDetails currentUser = userDetailsRepository
                .findByUserIdWithOrganization(currentUserId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "User not found with id : " + currentUserId
                        ));

        if (currentUser.getOrganization() == null) {
            throw new RuntimeException(
                    "User is not associated with any organization"
            );
        }

        UserDetailsDto userDto = request.getUser();

        if (userDto.getUserEmail() == null
                || userDto.getUserEmail().isBlank()) {

            throw new RuntimeException("User email is required");
        }

        if (userDto.getPassword() == null
                || userDto.getPassword().isBlank()) {

            throw new RuntimeException("Password is required");
        }

        if (userDetailsRepository.existsByUserEmail(
                userDto.getUserEmail())) {

            throw new RuntimeException(
                    "User already exists with email : "
                            + userDto.getUserEmail()
            );
        }

        if (userDto.getPharmaRolesDto() == null
                || userDto.getPharmaRolesDto().getRoleId() == null) {

            throw new RuntimeException("Role is required");
        }

        Long roleId = userDto.getPharmaRolesDto().getRoleId();

        PharmaRoles role = pharmaRolesRepository
                .findById(roleId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Role not found with id : " + roleId
                        ));

        UserDetails user =
                userDetailsMapper.toEntity(userDto, role);

        // Generate backend user ID
        user.setUserId(
                userIdGeneratorService.generateUserId()
        );

        user.setPassword(
                passwordEncoder.encode(userDto.getPassword())
        );

        user.setOrganization(
                currentUser.getOrganization()
        );

        user.setCreatedAt(LocalDateTime.now());
        user.setIsRejected(Boolean.FALSE);
        user.setUserStatus("Active");

        attachPharmacies(
                user,
                request.getPharmacyIds(),
                currentUser.getOrganization().getOrganizationId()
        );

        attachWarehouses(
                user,
                request.getWarehouseIds(),
                currentUser.getOrganization().getOrganizationId()
        );

        List<FeaturePermissionsDto> grantedPermissions =
                attachPermissions(
                        user,
                        request.getPermissions()
                );

        UserDetails savedUser =
                userDetailsRepository.save(user);

        userAuditRecorder.record(
                UserAuditAction.USER_CREATED,
                currentUser,
                savedUser,
                "New user account created");

        return new CreateUserResponseDto(
                userDetailsMapper.toDto(savedUser),
                grantedPermissions
        );
    }

    @Override
    public UserDetailsDto updateUser(
            String currentUserId,
            String userId,
            UpdateUserRequestDto request) {

        UserDetails user = getUserInSameOrganization(currentUserId, userId);

        Long organizationId = getOrganizationIdOfUser(currentUserId);

        // Records what actually changed, for the audit line.
        List<String> changedFields = new ArrayList<>();

        UserDetailsDto details = request == null ? null : request.getUser();

        if (details != null) {

            // Email and password are deliberately not editable here, and are
            // ignored even when present in the body.

            if (details.getFullName() != null
                    && !details.getFullName().equals(user.getFullName())) {
                user.setFullName(details.getFullName().trim());
                changedFields.add("name");
            }

            if (details.getUserPhone() != null
                    && !details.getUserPhone().equals(user.getUserPhone())) {
                user.setUserPhone(details.getUserPhone().trim());
                changedFields.add("phone");
            }

            if (details.getEmployeeId() != null
                    && !details.getEmployeeId().equals(user.getEmployeeId())) {

                user.setEmployeeId(details.getEmployeeId().trim());
                changedFields.add("employee id");
            }

            if (details.getDepartment() != null
                    && !details.getDepartment().equals(user.getDepartment())) {
                user.setDepartment(details.getDepartment().trim());
                changedFields.add("department");
            }

            if (details.getGender() != null
                    && !details.getGender().equals(user.getGender())) {
                user.setGender(details.getGender().trim());
                changedFields.add("gender");
            }

            if (details.getDob() != null
                    && !details.getDob().equals(user.getDob())) {
                user.setDob(details.getDob());
                changedFields.add("date of birth");
            }

            // Designation is the role.
            if (details.getPharmaRolesDto() != null
                    && details.getPharmaRolesDto().getRoleId() != null) {

                Long roleId = details.getPharmaRolesDto().getRoleId();

                boolean roleChanged = user.getRole() == null
                        || !roleId.equals(user.getRole().getRoleId());

                if (roleChanged) {

                    PharmaRoles role = pharmaRolesRepository.findById(roleId)
                            .orElseThrow(() -> new RuntimeException(
                                    "Role not found with id : " + roleId));

                    user.setRole(role);
                    changedFields.add("role");
                }
            }
        }

        // Absent means "leave as is"; present means "replace with exactly this".
        boolean replacePharmacies = request != null && request.getPharmacyIds() != null;
        boolean replacePermissions = request != null && request.getPermissions() != null;

        if (replacePharmacies) {
            user.getPharmacies().clear();
        }

        if (replacePermissions) {
            user.getFeaturePermissions().clear();
        }

        // The removals have to reach the database before the replacements are
        // added. Without this flush Hibernate orders the inserts first, and
        // re-granting a permission the user already holds violates the
        // (user_id, feature_id, permission_id) unique constraint.
        if (replacePharmacies || replacePermissions) {
            userDetailsRepository.saveAndFlush(user);
        }

        if (replacePharmacies) {

            attachPharmacies(
                    user,
                    request.getPharmacyIds(),
                    organizationId);

            changedFields.add("pharmacies");
        }

        if (replacePermissions) {

            attachPermissions(
                    user,
                    request.getPermissions());

            changedFields.add("permissions");
        }

        user.setModifiedBy(currentUserId);
        user.setModifiedAt(LocalDateTime.now());

        UserDetails savedUser = userDetailsRepository.save(user);

        if (!changedFields.isEmpty()) {

            userAuditRecorder.record(
                    UserAuditAction.USER_UPDATED,
                    userDetailsRepository.findById(currentUserId).orElse(null),
                    savedUser,
                    "Updated " + String.join(", ", changedFields));
        }

        return userDetailsMapper.toDto(savedUser);
    }


    private void attachPharmacies(
            UserDetails user,
            List<String> pharmacyIds,
            Long organizationId) {

        if (pharmacyIds == null || pharmacyIds.isEmpty()) {
            return;
        }

        Set<String> uniqueIds = new LinkedHashSet<>(pharmacyIds);
        uniqueIds.remove(null);

        if (uniqueIds.isEmpty()) {
            return;
        }

        Map<String, PharmacyDetails> pharmaciesById = pharmacyDetailsRepository
                .findAllById(uniqueIds)
                .stream()
                .collect(Collectors.toMap(
                        PharmacyDetails::getPharmacyId,
                        Function.identity()));

        for (String pharmacyId : uniqueIds) {

            PharmacyDetails pharmacy = pharmaciesById.get(pharmacyId);

            if (pharmacy == null) {
                throw new RuntimeException(
                        "Pharmacy not found with id : " + pharmacyId);
            }

            if (pharmacy.getOrganization() == null
                    || !organizationId.equals(
                            pharmacy.getOrganization().getOrganizationId())) {
                throw new RuntimeException(
                        "Pharmacy does not belong to your organization : " + pharmacyId);
            }

            user.getPharmacies().add(pharmacy);
        }
    }

    // OLD: single warehouse per user.
    // private void attachWarehouse(
    //         UserDetails user,
    //         String warehouseId,
    //         Long organizationId) {
    //
    //     if (warehouseId == null || warehouseId.isBlank()) {
    //         return;
    //     }
    //
    //     Warehouse warehouse = warehouseRepository
    //             .findById(warehouseId)
    //             .orElseThrow(() -> new RuntimeException(
    //                     "Warehouse not found with id : " + warehouseId));
    //
    //     if (warehouse.getOrganization() == null
    //             || !organizationId.equals(
    //                     warehouse.getOrganization().getOrganizationId())) {
    //         throw new RuntimeException(
    //                 "Warehouse does not belong to your organization : " + warehouseId);
    //     }
    //
    //     user.setWarehouse(warehouse);
    // }

    private void attachWarehouses(
            UserDetails user,
            List<String> warehouseIds,
            Long organizationId) {

        if (warehouseIds == null || warehouseIds.isEmpty()) {
            return;
        }

        Set<String> uniqueIds = new LinkedHashSet<>(warehouseIds);
        uniqueIds.remove(null);

        if (uniqueIds.isEmpty()) {
            return;
        }

        Map<String, Warehouse> warehousesById = warehouseRepository
                .findAllById(uniqueIds)
                .stream()
                .collect(Collectors.toMap(
                        Warehouse::getWarehouseId,
                        Function.identity()));

        for (String warehouseId : uniqueIds) {

            Warehouse warehouse = warehousesById.get(warehouseId);

            if (warehouse == null) {
                throw new RuntimeException(
                        "Warehouse not found with id : " + warehouseId);
            }

            if (warehouse.getOrganization() == null
                    || !organizationId.equals(
                            warehouse.getOrganization().getOrganizationId())) {
                throw new RuntimeException(
                        "Warehouse does not belong to your organization : " + warehouseId);
            }

            user.getWarehouses().add(warehouse);
        }
    }

    private List<FeaturePermissionsDto> attachPermissions(
            UserDetails user,
            List<FeaturePermissionsDto> permissions) {

        if (permissions == null || permissions.isEmpty()) {
            return List.of();
        }

        Map<Long, Set<Long>> merged = new LinkedHashMap<>();

        for (FeaturePermissionsDto featurePermissions : permissions) {

            if (featurePermissions.getPermissionIds() == null
                    || featurePermissions.getPermissionIds().isEmpty()) {
                continue;
            }

            Set<Long> permissionIds = merged.computeIfAbsent(
                    featurePermissions.getFeatureId(),
                    featureId -> new LinkedHashSet<>());

            for (Long permissionId : featurePermissions.getPermissionIds()) {
                if (permissionId != null) {
                    permissionIds.add(permissionId);
                }
            }
        }

        merged.values().removeIf(Set::isEmpty);

        if (merged.isEmpty()) {
            return List.of();
        }

        Map<Long, PharmaFeature> features = pharmaFeatureRepository
                .findAllById(merged.keySet())
                .stream()
                .collect(Collectors.toMap(
                        PharmaFeature::getFeatureId,
                        Function.identity()));

        Set<Long> allPermissionIds = merged.values()
                .stream()
                .flatMap(Set::stream)
                .collect(Collectors.toSet());

        Map<Long, PharmaPermission> permissionsById = pharmaPermissionRepository
                .findAllById(allPermissionIds)
                .stream()
                .collect(Collectors.toMap(
                        PharmaPermission::getPermissionId,
                        Function.identity()));

        for (Long permissionId : allPermissionIds) {
            if (!permissionsById.containsKey(permissionId)) {
                throw new RuntimeException(
                        "Permission not found with id : " + permissionId);
            }
        }

        List<FeaturePermissionsDto> granted = new ArrayList<>();

        for (Map.Entry<Long, Set<Long>> entry : merged.entrySet()) {

            PharmaFeature feature = features.get(entry.getKey());

            if (feature == null) {
                throw new RuntimeException("Feature not found with id : " + entry.getKey());
            }

            for (Long permissionId : entry.getValue()) {

                UserFeaturePermission row = new UserFeaturePermission();
                row.setUser(user);
                row.setFeature(feature);
                row.setPermission(permissionsById.get(permissionId));

                user.getFeaturePermissions().add(row);
            }

            FeaturePermissionsDto grantedFeature = new FeaturePermissionsDto();
            grantedFeature.setFeatureId(feature.getFeatureId());
            grantedFeature.setPermissionIds(new ArrayList<>(entry.getValue()));

            granted.add(grantedFeature);
        }

        return granted;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSummaryDto> getAllUsers(String currentUserId) {

        Long organizationId = getOrganizationIdOfUser(currentUserId);

        return userDetailsRepository
                .findAllByOrganizationIdWithPharmacies(organizationId)
                .stream()
                .map(userDetailsMapper::toSummaryDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserSummaryDto> getUserPage(
            String currentUserId, int page, int size, UserListFilter filter) {

        UserDetails caller = getUserWithOrganization(currentUserId);
        UserListFilter f = filter == null ? new UserListFilter() : filter;

        Page<UserDetails> users = userDetailsRepository.findAll(
                userListSpec(
                        caller.getOrganization().getOrganizationId(),
                        isSuperAdmin(caller.getRole()),
                        FuzzySearch.normalize(f.getSearch()),
                        trimToEmpty(f.getRole()),
                        trimToEmpty(f.getLocation()),
                        trimToEmpty(f.getStatus())),
                PageResponse.request(page, size, userListSort(f.getSort())));

        // The page only picked the users; their pharmacies and warehouses are
        // loaded in one more query, then put back in the page's order.
        List<String> userIds = users.getContent().stream().map(UserDetails::getUserId).toList();

        Map<String, UserDetails> loaded = userIds.isEmpty()
                ? Map.of()
                : userDetailsRepository.findAllByUserIdInWithPharmacies(userIds).stream()
                        .collect(Collectors.toMap(UserDetails::getUserId, Function.identity(), (a, b) -> a));

        List<UserSummaryDto> content = userIds.stream()
                .map(loaded::get)
                .filter(Objects::nonNull)
                .map(userDetailsMapper::toSummaryDto)
                .toList();

        return PageResponse.of(users, content);
    }

    @Override
    @Transactional(readOnly = true)
    public UserFilterOptionsDto getUserFilterOptions(String currentUserId) {

        UserDetails caller = getUserWithOrganization(currentUserId);
        boolean includeSuperAdmins = isSuperAdmin(caller.getRole());

        Set<String> roles = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> locations = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        for (UserDetailsRepository.UserRoleCityRow row :
                userDetailsRepository.findRoleCitiesByOrganizationId(
                        caller.getOrganization().getOrganizationId())) {

            // The same users the list shows: a Super Admin's role and cities
            // are only offered to another Super Admin.
            if (!includeSuperAdmins && isSuperAdminRoleName(row.getRoleName())) {
                continue;
            }

            if (row.getRoleName() != null && !row.getRoleName().isBlank()) {
                roles.add(row.getRoleName());
            }
            if (row.getPharmacyCity() != null && !row.getPharmacyCity().isBlank()) {
                locations.add(row.getPharmacyCity());
            }
        }

        return new UserFilterOptionsDto(new ArrayList<>(roles), new ArrayList<>(locations));
    }

    // Users of one organization, narrowed by the list's filters. Super Admins
    // are left out unless includeSuperAdmins.
    private static Specification<UserDetails> userListSpec(
            Long organizationId, boolean includeSuperAdmins,
            String term, String role, String location, String status) {

        return (root, query, cb) -> {

            Join<UserDetails, PharmaRoles> roleJoin = root.join("role", JoinType.LEFT);

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organization").get("organizationId"), organizationId));

            if (!includeSuperAdmins) {
                predicates.add(cb.or(
                        cb.isNull(roleJoin.get("roleName")),
                        cb.notEqual(lettersOnly(cb, roleJoin.get("roleName")), SUPER_ADMIN_LETTERS)));
            }

            if (!term.isEmpty()) {
                predicates.add(FuzzySearch.anyContains(
                        cb,
                        term,
                        root.get("fullName"),
                        root.get("userEmail"),
                        root.get("employeeId")));
            }

            if (!role.isEmpty()) {
                predicates.add(cb.equal(roleJoin.get("roleName"), role));
            }

            // A subquery rather than a join, so a user at two pharmacies in the
            // city is not counted twice.
            if (!location.isEmpty()) {
                Subquery<String> atLocation = query.subquery(String.class);
                Root<UserDetails> user = atLocation.from(UserDetails.class);
                Join<UserDetails, PharmacyDetails> pharmacy = user.join("pharmacies");
                atLocation.select(user.get("userId")).where(
                        cb.equal(user.get("userId"), root.get("userId")),
                        cb.equal(pharmacy.get("pharmacyCity"), location));
                predicates.add(cb.exists(atLocation));
            }

            // The list shows a user with no status as Inactive, so the filter does too.
            if (!status.isEmpty()) {
                Predicate matches = cb.equal(root.get("userStatus"), status);
                predicates.add(INACTIVE_STATUS.equalsIgnoreCase(status)
                        ? cb.or(matches, cb.isNull(root.get("userStatus")))
                        : matches);
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    // By full name when asked (case ignored), always with the user id last so
    // pages don't overlap.
    private static Sort userListSort(String sort) {

        Sort byId = Sort.by(Sort.Direction.ASC, "userId");

        if ("asc".equalsIgnoreCase(sort)) {
            return Sort.by(Sort.Order.asc("fullName").ignoreCase()).and(byId);
        }
        if ("desc".equalsIgnoreCase(sort)) {
            return Sort.by(Sort.Order.desc("fullName").ignoreCase()).and(byId);
        }
        return byId;
    }

    // The role name reduced to lower-case letters, so "SUPER ADMIN",
    // "Super_Admin" and "superadmin" all read as "superadmin" (the same rule
    // the user list screen used).
    private static Expression<String> lettersOnly(CriteriaBuilder cb, Expression<String> value) {

        return cb.function(
                "regexp_replace",
                String.class,
                cb.lower(value),
                cb.literal("[^a-z]"),
                cb.literal(""),
                cb.literal("g"));
    }

    private static boolean isSuperAdmin(PharmaRoles role) {
        return role != null && isSuperAdminRoleName(role.getRoleName());
    }

    private static boolean isSuperAdminRoleName(String roleName) {
        return roleName != null
                && SUPER_ADMIN_LETTERS.equals(roleName.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", ""));
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserPharmacyNameDto> getUserNames(String currentUserId, List<String> pharmacyIds) {

        Long organizationId = getOrganizationIdOfUser(currentUserId);

        List<String> requested = pharmacyIds == null ? List.of() : pharmacyIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .map(String::trim)
                .distinct()
                .toList();

        List<UserDetailsRepository.UserPharmacyRow> rows = requested.isEmpty()
                ? userDetailsRepository.findUserPharmaciesByOrganizationId(organizationId)
                : userDetailsRepository.findUserPharmaciesByOrganizationIdAndPharmacyIds(organizationId, requested);

        // Rows come ordered by user, one per pharmacy; fold them into one entry per user.
        Map<String, UserPharmacyNameDto> users = new LinkedHashMap<>();

        for (UserDetailsRepository.UserPharmacyRow row : rows) {
            UserPharmacyNameDto user = users.computeIfAbsent(row.getUserId(),
                    id -> new UserPharmacyNameDto(id, row.getUserName(), new ArrayList<>()));

            if (row.getPharmacyId() != null) {
                user.getPharmacyIds().add(row.getPharmacyId());
            }
        }

        return new ArrayList<>(users.values());
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetailsDto getUserById(String currentUserId, String userId) {

        UserDetails user = getUserInSameOrganization(currentUserId, userId);

        return userDetailsMapper.toDto(user);
    }


    @Override
    public UserDetailsDto getById(String userId) {

        UserDetails user = userDetailsRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return userDetailsMapper.toDto(user);
    }

    @Override
    public List<FeaturePermissionsDto> updateUserPermissions(
            String currentUserId,
            String userId,
            AssignPermissionsRequestDto request) {

        UserDetails user = getUserInSameOrganization(currentUserId, userId);

        userFeaturePermissionRepository.deleteByUser_UserId(userId);
        userFeaturePermissionRepository.flush();

        user.getFeaturePermissions().clear();

        List<FeaturePermissionsDto> granted = attachPermissions(
                user,
                request == null ? null : request.getPermissions());

        userDetailsRepository.save(user);

        userAuditRecorder.record(
                UserAuditAction.PERMISSIONS_UPDATED,
                userDetailsRepository.findById(currentUserId).orElse(null),
                user,
                "Permissions updated (" + granted.size() + " features granted)");

        return granted;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeaturePermissionsDto> getUserPermissions(
            String currentUserId,
            String userId) {

        getUserInSameOrganization(currentUserId, userId);

        Map<Long, List<Long>> permissionsByFeature = new LinkedHashMap<>();

        for (UserFeaturePermission row :
                userFeaturePermissionRepository.findAllByUserIdWithFeature(userId)) {

            permissionsByFeature
                    .computeIfAbsent(
                            row.getFeature().getFeatureId(),
                            featureId -> new ArrayList<>())
                    .add(row.getPermission().getPermissionId());
        }

        List<FeaturePermissionsDto> result = new ArrayList<>();

        for (Map.Entry<Long, List<Long>> entry : permissionsByFeature.entrySet()) {
            FeaturePermissionsDto dto = new FeaturePermissionsDto();
            dto.setFeatureId(entry.getKey());
            dto.setPermissionIds(entry.getValue());
            result.add(dto);
        }

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public CurrentUserPermissionsDto getCurrentUserPermissions(String currentUserId) {

        UserDetails user = userDetailsRepository
                .findById(currentUserId)
                .orElseThrow(() ->
                        new RuntimeException("User not found with id : " + currentUserId));

        // Format each granted permission as MODULE/FEATURE/PERMISSION
        // e.g. PURCHASE/PURCHASE/VIEW, WAREHOUSE_DISTRIBUTION/WAREHOUSE_DISTRIBUTION/VIEW
        // Same format is used as a Spring Security authority (see CustomUserDetails).
        List<String> permissionCodes = userFeaturePermissionRepository
                .findAllByUserIdWithFeature(currentUserId)
                .stream()
                .map(PermissionCodeFormatter::format)
                .distinct()
                .collect(Collectors.toList());

        return new CurrentUserPermissionsDto(
                user.getUserId(),
                user.getRole().getRoleName(),
                permissionCodes);
    }

    @Override
    public UserImageDto uploadUserImage(
            String currentUserId,
            String userId,
            MultipartFile image) {

        return uploadUserImage(currentUserId, userId, image, false);
    }

    @Override
    public UserImageDto uploadUserImage(
            String currentUserId,
            String userId,
            MultipartFile image,
            boolean partOfCreate) {

        if (image == null || image.isEmpty()) {
            throw new RuntimeException("Image file is required");
        }

        String contentType = image.getContentType();

        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new RuntimeException("Only image files are allowed");
        }

        UserDetails user = getUserInSameOrganization(currentUserId, userId);

        String key = buildUserImageKey(userId, image.getOriginalFilename());

        String imageUrl;

        try {
            imageUrl = s3Service.uploadFile(key, image);
        } catch (IOException e) {
            throw new RuntimeException("Failed to upload image", e);
        }

        String oldImageUrl = user.getImageUrl();

        user.setImageUrl(imageUrl);
        userDetailsRepository.save(user);

        deleteOldImageQuietly(oldImageUrl);

        // An upload from the create-user wizard belongs to USER_CREATED, not to a
        // separate edit. The oldImageUrl check is the fallback for callers that
        // do not send the flag: a first image is part of setting the account up.
        boolean firstImage = oldImageUrl == null || oldImageUrl.isBlank();

        if (!partOfCreate && !firstImage) {

            userAuditRecorder.record(
                    UserAuditAction.USER_UPDATED,
                    userDetailsRepository.findById(currentUserId).orElse(null),
                    user,
                    "Profile image updated");
        }

        return new UserImageDto(user.getUserId(), imageUrl);
    }

    @Override
    public UserStatusDto updateUserStatus(
            String currentUserId,
            String userId,
            String userStatus) {

        String normalizedStatus = normalizeStatus(userStatus);

        if (currentUserId.equals(userId)
                && !"Active".equals(normalizedStatus)) {
            throw new RuntimeException("You cannot deactivate your own account");
        }

        UserDetails user = getUserInSameOrganization(currentUserId, userId);

        user.setUserStatus(normalizedStatus);
        user.setModifiedAt(LocalDateTime.now());
        user.setModifiedBy(currentUserId);

        userDetailsRepository.save(user);

        userAuditRecorder.record(
                UserAuditAction.USER_STATUS_CHANGED,
                userDetailsRepository.findById(currentUserId).orElse(null),
                user,
                "Status changed to " + normalizedStatus);

        return new UserStatusDto(user.getUserId(), user.getUserStatus());
    }

    private String normalizeStatus(String userStatus) {

        if (userStatus == null || userStatus.isBlank()) {
            throw new RuntimeException("User status is required");
        }

        String status = userStatus.trim();

        if ("Active".equalsIgnoreCase(status)) {
            return "Active";
        }

        if ("Inactive".equalsIgnoreCase(status)) {
            return "Inactive";
        }

        throw new RuntimeException(
                "Invalid user status : " + status + ". Allowed values are Active, Inactive");
    }

    private String buildUserImageKey(String userId, String originalFilename) {

        String extension = "";

        if (originalFilename != null) {
            int dotIndex = originalFilename.lastIndexOf('.');
            if (dotIndex >= 0) {
                extension = originalFilename.substring(dotIndex).toLowerCase();
            }
        }

        String timestamp = LocalDateTime.now().format(IMAGE_TIMESTAMP_FORMAT);

        return "users/" + userId + "/profile/PROFILE_" + timestamp + extension;
    }

    private void deleteOldImageQuietly(String oldImageUrl) {

        if (oldImageUrl == null || oldImageUrl.isBlank()) {
            return;
        }

        try {
            s3Service.deleteFile(s3Service.extractKeyFromUrl(oldImageUrl));
        } catch (Exception e) {
            // Old image may be external or already gone; replacing it should not fail the upload
        }
    }

    private UserDetails getUserInSameOrganization(String currentUserId, String userId) {

        Long organizationId = getOrganizationIdOfUser(currentUserId);

        return userDetailsRepository
                .findByUserIdWithOrganization(userId)
                .filter(u -> u.getOrganization() != null
                        && organizationId.equals(u.getOrganization().getOrganizationId()))
                .orElseThrow(() ->
                        new RuntimeException("User not found in your organization with id : " + userId));
    }

    private Long getOrganizationIdOfUser(String userId) {

        return getUserWithOrganization(userId).getOrganization().getOrganizationId();
    }

    // The user with their organization loaded; fails if they have none.
    private UserDetails getUserWithOrganization(String userId) {

        UserDetails user = userDetailsRepository
                .findByUserIdWithOrganization(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found with id : " + userId));

        if (user.getOrganization() == null) {
            throw new RuntimeException("User is not associated with any organization");
        }

        return user;
    }

//    @Override
//    public void deleteUserByPharmacyRegistrationId(String pharmacyRegistrationId) {
//
//        UserDetails user = userDetailsRepository
//                .findByPharmacyRegistrationId(pharmacyRegistrationId)
//                .orElseThrow(() ->
//                        new RuntimeException("User not found with Pharmacy Registration Id : "
//                                + pharmacyRegistrationId));
//
//        userDetailsRepository.delete(user);
//    }

    public boolean checkEmailExists(String email) {
        return userDetailsRepository.existsByUserEmail(email);
    }



    @Override
    public boolean checkEmployeeIdExists(String employeeId, UserDetails user) {

        // Load the user together with its organization (organization is LAZY),
        // since one user can access multiple pharmacies under the same organization.
        UserDetails persistentUser = userDetailsRepository.findByUserIdWithOrganization(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (persistentUser.getOrganization() == null) {
            throw new RuntimeException("User is not mapped to any organization.");
        }

        Long organizationId = persistentUser.getOrganization().getOrganizationId();

        // OLD: employee id uniqueness was scoped to the current pharmacy. Since a
        // single user can belong to multiple pharmacies within one organization,
        // scope the check to the organization instead.
        // String pharmacyId = pharmacyContext.getCurrentPharmacy();
        //
        // boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
        //         pharmacyId,
        //         persistentUser.getUserId());
        //
        // if (!valid) {
        //     throw new RuntimeException("You are not authorized to use this pharmacy.");
        // }
        //
        // return userDetailsRepository.existsByEmployeeIdAndPharmacyId(
        //         employeeId,
        //         pharmacyId
        // );

        return userDetailsRepository.existsByEmployeeIdAndOrganizationId(
                employeeId,
                organizationId
        );
    }
}