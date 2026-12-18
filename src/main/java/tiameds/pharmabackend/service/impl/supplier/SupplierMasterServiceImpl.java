package tiameds.pharmabackend.service.impl.supplier;

import jakarta.persistence.criteria.Predicate;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import tiameds.pharmabackend.context.LocationContext;
import tiameds.pharmabackend.context.LocationContextResolver;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.supplier.SupplierDuplicateCheckResponse;
import tiameds.pharmabackend.dto.supplier.SupplierFilterOptionsDto;
import tiameds.pharmabackend.dto.supplier.SupplierListFilter;
import tiameds.pharmabackend.dto.supplier.SupplierMasterDto;
import tiameds.pharmabackend.entity.PharmacyDetails;
import tiameds.pharmabackend.entity.PharmacyOrganization;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.entity.supplier.SupplierMaster;
import tiameds.pharmabackend.entity.warehouse.Warehouse;
import tiameds.pharmabackend.enums.SupplierStatus;
import tiameds.pharmabackend.mapper.supplier.SupplierMasterMapper;
import tiameds.pharmabackend.repository.PharmacyDetailsRepository;
import tiameds.pharmabackend.repository.PharmacyOrganizationRepository;
import tiameds.pharmabackend.repository.UserDetailsRepository;
import tiameds.pharmabackend.repository.supplier.SupplierMasterRepository;
import tiameds.pharmabackend.repository.support.FuzzySearch;
import tiameds.pharmabackend.repository.warehouse.WarehouseRepository;
import tiameds.pharmabackend.service.supplier.SupplierMasterService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class SupplierMasterServiceImpl implements SupplierMasterService {

    private final SupplierMasterRepository supplierMasterRepository;
    private final SupplierMasterMapper supplierMasterMapper;
    private final UserDetailsRepository userDetailsRepository;
    private final PharmacyDetailsRepository pharmacyDetailsRepository;
    private final PharmacyOrganizationRepository organizationRepository;
    private final WarehouseRepository warehouseRepository;
    private final LocationContextResolver locationContextResolver;

    @Override
    public SupplierMasterDto createSupplier(
            SupplierMasterDto supplierDto,
            UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        SupplierMaster supplier = supplierMasterMapper.toEntity(supplierDto);

        if (location.isWarehouse()) {
            // Warehouse supplier: scoped to the manager's warehouse (already authorized
            // because the warehouse is derived from the user's own binding).
            supplier.setPharmacyId(null);
            supplier.setWarehouseId(location.getLocationId());
        } else {
            String pharmacyId = location.getLocationId();
            boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                    pharmacyId,
                    persistentUser.getUserId());
            if (!valid) {
                throw new RuntimeException("You are not authorized to use this pharmacy.");
            }
            supplier.setPharmacyId(pharmacyId);
            supplier.setWarehouseId(null);
        }

        validateNoDuplicateSupplier(supplierDto, location, null);

        supplier.setStatus(SupplierStatus.ACTIVE);

        supplier.setCreatedBy(String.valueOf(persistentUser.getUserId()));
        supplier.setCreatedAt(LocalDateTime.now());

        supplier.setModifiedBy(null);
        supplier.setModifiedAt(null);

        SupplierMaster savedSupplier =
                supplierMasterRepository.save(supplier);

        return supplierMasterMapper.toDto(savedSupplier);
    }


    @Override
    public List<SupplierMasterDto> getAllSuppliers(UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (location.isWarehouse()) {
            return supplierMasterRepository.findByWarehouseId(location.getLocationId())
                    .stream()
                    .map(supplierMasterMapper::toDto)
                    .collect(Collectors.toList());
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        return supplierMasterRepository.findByPharmacyId(pharmacyId)
                .stream()
                .map(supplierMasterMapper::toDto)
                .collect(Collectors.toList());
    }


    @Override
    public PageResponse<SupplierMasterDto> getSupplierPage(
            UserDetails user, int page, int size, SupplierListFilter filter) {

        LocationContext location = resolveListLocation(user);
        SupplierListFilter f = filter != null ? filter : new SupplierListFilter();

        String state = f.getState() == null ? "" : f.getState().trim();

        // Default order is the id, as the unpaged list came back; the id is
        // unique, so pages never overlap.
        Page<SupplierMaster> supplierPage = supplierMasterRepository.findAll(
                supplierListSpec(
                        location.isWarehouse() ? "warehouseId" : "pharmacyId",
                        location.getLocationId(),
                        FuzzySearch.normalize(f.getSearch()),
                        parseStatusFilter(f.getStatus()),
                        isAll(state) ? "" : state),
                PageResponse.request(page, size, Sort.by(Sort.Direction.ASC, "supplierId")));

        return PageResponse.of(
                supplierPage,
                supplierPage.getContent().stream().map(supplierMasterMapper::toDto).toList());
    }


    @Override
    public SupplierFilterOptionsDto getSupplierFilterOptions(UserDetails user) {

        LocationContext location = resolveListLocation(user);

        List<String> states = location.isWarehouse()
                ? supplierMasterRepository.findDistinctStatesByWarehouseId(location.getLocationId())
                : supplierMasterRepository.findDistinctStatesByPharmacyId(location.getLocationId());

        // Trimmed, blanks skipped, de-duplicated and sorted ignoring case.
        TreeSet<String> sorted = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String state : states) {
            if (state != null && !state.isBlank()) {
                sorted.add(state.trim());
            }
        }

        return new SupplierFilterOptionsDto(new ArrayList<>(sorted));
    }

    // The caller's current warehouse or pharmacy; a pharmacy must be one the
    // user belongs to (same rule as getAllSuppliers).
    private LocationContext resolveListLocation(UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (!location.isWarehouse()
                && !pharmacyDetailsRepository.existsUserPharmacy(
                        location.getLocationId(), persistentUser.getUserId())) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        return location;
    }

    private static boolean isAll(String value) {
        String letters = FuzzySearch.normalize(value);
        return letters.isEmpty() || letters.equals("all")
                || letters.equals("allstatus") || letters.equals("allstates");
    }

    // Status filter as a predicate builder input: null = no filter. "Active"
    // matches every supplier that is not INACTIVE, as the list screen shows
    // them; "Inactive" / "Blocked" match that status exactly.
    private static SupplierStatusFilter parseStatusFilter(String status) {

        if (isAll(status)) {
            return null;
        }

        return switch (FuzzySearch.normalize(status)) {
            case "active" -> SupplierStatusFilter.ACTIVE;
            case "inactive" -> SupplierStatusFilter.INACTIVE;
            case "blocked" -> SupplierStatusFilter.BLOCKED;
            default -> throw new IllegalArgumentException("Unknown supplier status: " + status);
        };
    }

    private enum SupplierStatusFilter { ACTIVE, INACTIVE, BLOCKED }

    // Suppliers of one location (locationColumn is pharmacyId or warehouseId),
    // optionally narrowed by search, status and state.
    private static Specification<SupplierMaster> supplierListSpec(
            String locationColumn,
            String locationId,
            String term,
            SupplierStatusFilter status,
            String state) {

        return (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(root.get(locationColumn), locationId));

            if (!term.isEmpty()) {
                predicates.add(FuzzySearch.anyContains(
                        cb,
                        term,
                        root.get("supplierName"),
                        root.get("gstinNo"),
                        root.get("contactPersonName")));
            }

            if (status == SupplierStatusFilter.ACTIVE) {
                predicates.add(cb.or(
                        cb.isNull(root.get("status")),
                        cb.notEqual(root.get("status"), SupplierStatus.INACTIVE)));
            } else if (status == SupplierStatusFilter.INACTIVE) {
                predicates.add(cb.equal(root.get("status"), SupplierStatus.INACTIVE));
            } else if (status == SupplierStatusFilter.BLOCKED) {
                predicates.add(cb.equal(root.get("status"), SupplierStatus.BLOCKED));
            }

            if (!state.isEmpty()) {
                predicates.add(cb.equal(cb.trim(root.get("state")), state));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }


    @Override
    public SupplierMasterDto getSupplierById(
            Long supplierId,
            UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        SupplierMaster supplier;

        if (location.isWarehouse()) {
            supplier = supplierMasterRepository
                    .findBySupplierIdAndWarehouseId(supplierId, location.getLocationId())
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
        } else {
            String pharmacyId = location.getLocationId();

            boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                    pharmacyId,
                    persistentUser.getUserId());

            if (!valid) {
                throw new RuntimeException("You are not authorized to use this pharmacy.");
            }

            supplier = supplierMasterRepository
                    .findBySupplierIdAndPharmacyId(supplierId, pharmacyId)
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
        }

        return supplierMasterMapper.toDto(supplier);
    }


    @Override
    public SupplierMasterDto updateSupplier(
            Long supplierId,
            SupplierMasterDto supplierDto,
            UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        SupplierMaster supplier;

        if (location.isWarehouse()) {
            supplier = supplierMasterRepository
                    .findBySupplierIdAndWarehouseId(supplierId, location.getLocationId())
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
        } else {
            String pharmacyId = location.getLocationId();

            boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                    pharmacyId,
                    persistentUser.getUserId());

            if (!valid) {
                throw new RuntimeException("You are not authorized to use this pharmacy.");
            }

            supplier = supplierMasterRepository
                    .findBySupplierIdAndPharmacyId(supplierId, pharmacyId)
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
        }

        validateNoDuplicateSupplier(supplierDto, location, supplierId);

        supplier.setSupplierName(supplierDto.getSupplierName());
        supplier.setDlno(supplierDto.getDlno());
        supplier.setGstinNo(supplierDto.getGstinNo());
        supplier.setPanNo(supplierDto.getPanNo());
        supplier.setDlExpiryDate(supplierDto.getDlExpiryDate());
        supplier.setIssuingAuthority(supplierDto.getIssuingAuthority());
        supplier.setFssaiNo(supplierDto.getFssaiNo());
        supplier.setContactPersonName(supplierDto.getContactPersonName());
        supplier.setMobileNumber(supplierDto.getMobileNumber());
        supplier.setSupplierEmail(supplierDto.getSupplierEmail());
        supplier.setAddress(supplierDto.getAddress());
        supplier.setBuildingNo(supplierDto.getBuildingNo());
        supplier.setPincode(supplierDto.getPincode());
        supplier.setCity(supplierDto.getCity());
        supplier.setDistrict(supplierDto.getDistrict());
        supplier.setState(supplierDto.getState());
        supplier.setBankName(supplierDto.getBankName());
        supplier.setAccountHolderName(supplierDto.getAccountHolderName());
        supplier.setAccountNumber(supplierDto.getAccountNumber());
        supplier.setIfscCode(supplierDto.getIfscCode());

        if (supplierDto.getStatus() != null) {
            supplier.setStatus(supplierDto.getStatus());
        }

        supplier.setModifiedBy(String.valueOf(persistentUser.getUserId()));
        supplier.setModifiedAt(LocalDateTime.now());

        SupplierMaster updatedSupplier =
                supplierMasterRepository.save(supplier);

        return supplierMasterMapper.toDto(updatedSupplier);
    }


    @Override
    public SupplierDuplicateCheckResponse checkDuplicateSupplier(
            SupplierMasterDto supplierDto,
            UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (location.isPharmacy()) {

            boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                    location.getLocationId(),
                    persistentUser.getUserId());

            if (!valid) {
                throw new RuntimeException("You are not authorized to use this pharmacy.");
            }
        }

        return findDuplicateSupplier(supplierDto, location, supplierDto.getSupplierId());
    }

    // Two suppliers of the same pharmacy or warehouse cannot share a GST, DL,
    // PAN or FSSAI number.
    private void validateNoDuplicateSupplier(
            SupplierMasterDto supplierDto,
            LocationContext location,
            Long excludeSupplierId) {

        SupplierDuplicateCheckResponse check =
                findDuplicateSupplier(supplierDto, location, excludeSupplierId);

        if (check.isDuplicate()) {
            throw new RuntimeException(String.join("; ", check.getMessages()));
        }
    }

    private SupplierDuplicateCheckResponse findDuplicateSupplier(
            SupplierMasterDto supplierDto,
            LocationContext location,
            Long excludeSupplierId) {

        String gstinNo = normalize(supplierDto.getGstinNo());
        String dlno = normalize(supplierDto.getDlno());
        String panNo = normalize(supplierDto.getPanNo());
        String fssaiNo = normalize(supplierDto.getFssaiNo());

        SupplierDuplicateCheckResponse response = new SupplierDuplicateCheckResponse();

        if (gstinNo == null && dlno == null && panNo == null && fssaiNo == null) {
            return response;
        }

        // -1 never matches a real id, so nothing is excluded on create.
        Long excludeId = excludeSupplierId != null ? excludeSupplierId : -1L;

        List<SupplierMaster> matches = location.isWarehouse()
                ? supplierMasterRepository.findDuplicatesInWarehouse(
                        location.getLocationId(), excludeId, gstinNo, dlno, panNo, fssaiNo)
                : supplierMasterRepository.findDuplicatesInPharmacy(
                        location.getLocationId(), excludeId, gstinNo, dlno, panNo, fssaiNo);

        for (SupplierMaster match : matches) {

            if (gstinNo != null && gstinNo.equals(normalize(match.getGstinNo())) && !response.isGstinNoExists()) {
                response.setGstinNoExists(true);
                response.getMessages().add("GST number already exists for supplier " + match.getSupplierName());
            }

            if (dlno != null && dlno.equals(normalize(match.getDlno())) && !response.isDlnoExists()) {
                response.setDlnoExists(true);
                response.getMessages().add("DL number already exists for supplier " + match.getSupplierName());
            }

            if (panNo != null && panNo.equals(normalize(match.getPanNo())) && !response.isPanNoExists()) {
                response.setPanNoExists(true);
                response.getMessages().add("PAN number already exists for supplier " + match.getSupplierName());
            }

            if (fssaiNo != null && fssaiNo.equals(normalize(match.getFssaiNo())) && !response.isFssaiNoExists()) {
                response.setFssaiNoExists(true);
                response.getMessages().add("FSSAI number already exists for supplier " + match.getSupplierName());
            }
        }

        // A supplier can't carry the GSTIN of its own business: neither the
        // business GSTIN nor that of any of the business's pharmacies.
        if (gstinNo != null
                && isGstinChanged(gstinNo, excludeSupplierId)
                && isOwnBusinessGstin(gstinNo, location)) {
            response.setGstinNoExists(true);
            // Starts with "GST number" so the frontend shows it under the GST field
            response.getMessages().add(
                    "GST number belongs to your own business or one of its pharmacies; a supplier cannot use it");
        }

        response.setDuplicate(!response.getMessages().isEmpty());

        return response;
    }

    // An existing supplier keeping its saved GSTIN isn't re-checked, so legacy
    // suppliers stay editable.
    private boolean isGstinChanged(String gstinNo, Long supplierId) {

        if (supplierId == null) {
            return true;
        }

        return supplierMasterRepository.findById(supplierId)
                .map(existing -> !gstinNo.equals(normalize(existing.getGstinNo())))
                .orElse(true);
    }

    private boolean isOwnBusinessGstin(String gstinNo, LocationContext location) {

        Optional<PharmacyOrganization> organization = location.isWarehouse()
                ? warehouseRepository.findById(location.getLocationId())
                        .map(Warehouse::getOrganization)
                : pharmacyDetailsRepository.findById(location.getLocationId())
                        .map(PharmacyDetails::getOrganization);

        return organization
                .map(PharmacyOrganization::getOrganizationId)
                .map(orgId -> organizationRepository.existsGstNumberWithinOrganization(gstinNo, orgId))
                .orElse(false);
    }

    // Trimmed and upper-cased so "29abcde1234f1z5 " and "29ABCDE1234F1Z5" match;
    // blank values are treated as not provided.
    private String normalize(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim().toUpperCase();
    }
}