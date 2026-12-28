package tiameds.pharmabackend.service.impl.warehouse;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import tiameds.pharmabackend.context.LocationContext;
import tiameds.pharmabackend.context.LocationContextResolver;
import tiameds.pharmabackend.dto.warehouse.StockIndentDetailsDto;
import tiameds.pharmabackend.dto.warehouse.StockIndentDto;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.entity.product.PackagingDetails;
import tiameds.pharmabackend.entity.product.ProductDetails;
import tiameds.pharmabackend.entity.warehouse.StockIndent;
import tiameds.pharmabackend.entity.warehouse.StockIndentDetails;
import tiameds.pharmabackend.mapper.warehouse.StockIndentMapper;
import tiameds.pharmabackend.repository.PharmacyDetailsRepository;
import tiameds.pharmabackend.repository.UserDetailsRepository;
import tiameds.pharmabackend.repository.product.PackagingDetailsRepository;
import tiameds.pharmabackend.repository.product.ProductDetailsRepository;
import tiameds.pharmabackend.repository.warehouse.StockIndentRepository;
import tiameds.pharmabackend.service.warehouse.StockIndentService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class StockIndentServiceImpl implements StockIndentService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_CLOSED = "CLOSED";

    private final StockIndentRepository stockIndentRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final PharmacyDetailsRepository pharmacyDetailsRepository;
    private final ProductDetailsRepository productDetailsRepository;
    private final PackagingDetailsRepository packagingDetailsRepository;
    private final LocationContextResolver locationContextResolver;

    @Override
    public StockIndentDto createStockIndent(StockIndentDto stockIndentDto, UserDetails user) {

        if (stockIndentDto == null) {
            throw new RuntimeException("Stock indent details are required");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        String pharmacyId = resolveUserPharmacy(persistentUser);

        String warehouseId = stockIndentDto.getToWarehouseId();

        if (warehouseId == null || warehouseId.isBlank()) {
            throw new RuntimeException("Warehouse id is required");
        }

        if (!locationContextResolver.warehouseInUserOrganization(warehouseId, persistentUser)) {
            throw new RuntimeException("This warehouse does not belong to your organization.");
        }

        if (stockIndentDto.getStockIndentDetails() == null
                || stockIndentDto.getStockIndentDetails().isEmpty()) {
            throw new RuntimeException("At least one stock indent line is required");
        }

        String actor = String.valueOf(persistentUser.getUserId());
        LocalDateTime now = LocalDateTime.now();

        StockIndent stockIndent = StockIndentMapper.toEntity(stockIndentDto);

        stockIndent.setStockIndentId(null);
        stockIndent.setFromPharmacyId(pharmacyId);
        stockIndent.setToWarehouseId(warehouseId);
        stockIndent.setStockIndentNo(generateStockIndentNo());
        stockIndent.setStockIndentDate(now);
        stockIndent.setRequestedBy(persistentUser.getUserId());
        // Every new indent is raised as PENDING; the status is not read from the request.
        stockIndent.setStockIndentStatus(STATUS_PENDING);

        // A new indent is open, so it can't carry a closure reason; that is only
        // set through closeStockIndent.
        stockIndent.setClosureReason(null);

        // Lines are rebuilt from managed product / packaging rows so nothing
        // the client sends for them (ids, audit fields) is trusted as-is.
        List<StockIndentDetails> details = resolveIndentDetails(stockIndent, stockIndentDto, actor, now);
        stockIndent.setStockIndentDetails(details);

        // Header totals are derived from the lines, not taken from the frontend.
        stockIndent.setTotalProducts((long) details.size());
        stockIndent.setLastUpdatedOn(now);
        stockIndent.setCreatedBy(actor);
        stockIndent.setCreatedAt(now);
        stockIndent.setModifiedBy(null);
        stockIndent.setModifiedAt(null);

        StockIndent savedStockIndent = stockIndentRepository.save(stockIndent);

        return StockIndentMapper.toDto(savedStockIndent);
    }

    @Override
    public List<StockIndentDto> getAllStockIndents(UserDetails user) {

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (location.isWarehouse()) {
            return stockIndentRepository.findByToWarehouseId(location.getLocationId())
                    .stream()
                    .map(StockIndentMapper::toDto)
                    .collect(Collectors.toList());
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        return stockIndentRepository.findByFromPharmacyId(pharmacyId)
                .stream()
                .map(StockIndentMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public StockIndentDto getStockIndentById(Long stockIndentId, UserDetails user) {

        if (stockIndentId == null) {
            throw new RuntimeException("Stock indent id is required");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocationContext location = locationContextResolver.resolve(persistentUser);

        StockIndent stockIndent = stockIndentRepository.findByIdWithDetails(stockIndentId)
                .orElseThrow(() -> new RuntimeException("Stock indent not found: " + stockIndentId));

        if (location.isWarehouse()) {

            if (!location.getLocationId().equals(stockIndent.getToWarehouseId())) {
                throw new RuntimeException("This stock indent was not sent to your warehouse.");
            }

            return StockIndentMapper.toDto(stockIndent);
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        if (!pharmacyId.equals(stockIndent.getFromPharmacyId())) {
            throw new RuntimeException("This stock indent does not belong to your pharmacy.");
        }

        return StockIndentMapper.toDto(stockIndent);
    }

    @Override
    public StockIndentDto closeStockIndent(
            Long stockIndentId,
            StockIndentDto stockIndentDto,
            UserDetails user) {

        if (stockIndentId == null) {
            throw new RuntimeException("Stock indent id is required");
        }

        if (stockIndentDto == null
                || stockIndentDto.getClosureReason() == null
                || stockIndentDto.getClosureReason().isBlank()) {
            throw new RuntimeException("Closure reason is required to close a stock indent");
        }

        UserDetails persistentUser = userDetailsRepository.findById(user.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        StockIndent stockIndent = stockIndentRepository.findByIdWithDetails(stockIndentId)
                .orElseThrow(() -> new RuntimeException("Stock indent not found: " + stockIndentId));

        /*
         * ---------------------------------------------------------
         * ROLE VALIDATION
         * ---------------------------------------------------------
         *
         * Only a SUPER ADMIN or a WAREHOUSE MANAGER can close an indent.
         * - Warehouse manager: the indent must be sent to one of the
         *   warehouses they are mapped to.
         * - Super admin: the indent's warehouse must be in their organization.
         */

        if (locationContextResolver.isWarehouseManager(persistentUser)) {

            if (!locationContextResolver.managedWarehouseIds(persistentUser)
                    .contains(stockIndent.getToWarehouseId())) {
                throw new RuntimeException("This stock indent was not sent to a warehouse you manage.");
            }

        } else if (locationContextResolver.isSuperAdmin(persistentUser)) {

            if (!locationContextResolver.warehouseInUserOrganization(
                    stockIndent.getToWarehouseId(),
                    persistentUser)) {
                throw new RuntimeException("This stock indent does not belong to your organization.");
            }

        } else {
            throw new RuntimeException(
                    "Only a Super Admin or a Warehouse Manager can close a stock indent.");
        }

        /*
         * ---------------------------------------------------------
         * STATUS VALIDATION
         * ---------------------------------------------------------
         */

        if (STATUS_CLOSED.equals(stockIndent.getStockIndentStatus())) {
            throw new RuntimeException("This stock indent is already closed.");
        }

        String actor = String.valueOf(persistentUser.getUserId());
        LocalDateTime now = LocalDateTime.now();

        stockIndent.setClosureReason(stockIndentDto.getClosureReason().trim());
        stockIndent.setStockIndentStatus(STATUS_CLOSED);
        stockIndent.setLastUpdatedOn(now);
        stockIndent.setModifiedBy(actor);
        stockIndent.setModifiedAt(now);

        StockIndent savedStockIndent = stockIndentRepository.save(stockIndent);

        return StockIndentMapper.toDto(savedStockIndent);
    }

    private List<StockIndentDetails> resolveIndentDetails(
            StockIndent stockIndent,
            StockIndentDto stockIndentDto,
            String actor,
            LocalDateTime now) {

        List<StockIndentDetails> details = new ArrayList<>();
        Set<String> seenLines = new HashSet<>();

        for (StockIndentDetailsDto dto : stockIndentDto.getStockIndentDetails()) {

            if (dto.getProductId() == null || dto.getProductId().isBlank()) {
                throw new RuntimeException("Product is required on every stock indent line");
            }

            if (dto.getRequestedQty() == null || dto.getRequestedQty() <= 0) {
                throw new RuntimeException(
                        "Requested quantity must be greater than zero for product " + dto.getProductId());
            }

            if (!seenLines.add(dto.getProductId() + "|" + dto.getPackagingId())) {
                throw new RuntimeException(
                        "Product " + dto.getProductId() + " is requested more than once on this indent");
            }

            ProductDetails product = productDetailsRepository.findById(dto.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found: " + dto.getProductId()));

            PackagingDetails packaging = null;

            if (dto.getPackagingId() != null && !dto.getPackagingId().isBlank()) {

                packaging = packagingDetailsRepository.findById(dto.getPackagingId())
                        .orElseThrow(() -> new RuntimeException("Packaging not found: " + dto.getPackagingId()));

                if (packaging.getProduct() != null
                        && !product.getProductId().equals(packaging.getProduct().getProductId())) {
                    throw new RuntimeException(
                            "Packaging " + dto.getPackagingId() + " does not belong to product "
                                    + dto.getProductId());
                }
            }

            StockIndentDetails detail = new StockIndentDetails();

            detail.setStockIndent(stockIndent);
            detail.setProduct(product);
            detail.setPackaging(packaging);
            detail.setRequestedQty(dto.getRequestedQty());
            detail.setCreatedBy(actor);
            detail.setCreatedAt(now);

            details.add(detail);
        }

        return details;
    }

    // A stock indent always goes from a pharmacy to a warehouse, so it can only
    // be raised from a pharmacy the user belongs to.
    private String resolveUserPharmacy(UserDetails persistentUser) {

        LocationContext location = locationContextResolver.resolve(persistentUser);

        if (!location.isPharmacy()) {
            throw new RuntimeException("A stock indent can only be raised from a pharmacy.");
        }

        String pharmacyId = location.getLocationId();

        boolean valid = pharmacyDetailsRepository.existsUserPharmacy(
                pharmacyId,
                persistentUser.getUserId());

        if (!valid) {
            throw new RuntimeException("You are not authorized to use this pharmacy.");
        }

        return pharmacyId;
    }

    // One sequence for all pharmacies, so no two indents share a number.
    private String generateStockIndentNo() {

        int year = LocalDate.now().getYear();
        String prefix = "SI-" + year + "-";

        List<String> latest = stockIndentRepository.findLatestStockIndentNo(
                prefix,
                PageRequest.of(0, 1)
        );

        int nextNumber = 1;

        if (!latest.isEmpty()) {
            String numberPart = latest.get(0).substring(prefix.length());
            nextNumber = Integer.parseInt(numberPart) + 1;
        }

        return prefix + String.format("%05d", nextNumber);
    }
}
