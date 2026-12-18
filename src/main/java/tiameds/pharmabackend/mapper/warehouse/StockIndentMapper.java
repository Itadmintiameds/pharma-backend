package tiameds.pharmabackend.mapper.warehouse;

import tiameds.pharmabackend.dto.warehouse.StockIndentDetailsDto;
import tiameds.pharmabackend.dto.warehouse.StockIndentDto;
import tiameds.pharmabackend.entity.product.PackagingDetails;
import tiameds.pharmabackend.entity.product.ProductDetails;
import tiameds.pharmabackend.entity.warehouse.StockIndent;
import tiameds.pharmabackend.entity.warehouse.StockIndentDetails;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class StockIndentMapper {

    private StockIndentMapper() {
    }

    // ---------------- StockIndent ----------------

    public static StockIndentDto toDto(StockIndent entity) {

        if (entity == null) {
            return null;
        }

        StockIndentDto dto = new StockIndentDto();

        dto.setStockIndentId(entity.getStockIndentId());
        dto.setFromPharmacyId(entity.getFromPharmacyId());
        dto.setToWarehouseId(entity.getToWarehouseId());
        dto.setStockIndentNo(entity.getStockIndentNo());
        dto.setStockIndentDate(entity.getStockIndentDate());
        dto.setRequestedBy(entity.getRequestedBy());
        dto.setRequestedTo(entity.getRequestedTo());
        dto.setTotalProducts(entity.getTotalProducts());
        dto.setLastUpdatedOn(entity.getLastUpdatedOn());
        dto.setStockIndentStatus(entity.getStockIndentStatus());
        dto.setStockIndentRemarks(entity.getStockIndentRemarks());
        dto.setClosureReason(entity.getClosureReason());
        dto.setCreatedBy(entity.getCreatedBy());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setModifiedBy(entity.getModifiedBy());
        dto.setModifiedAt(entity.getModifiedAt());
        dto.setStockIndentDetails(toDetailsDtoList(entity.getStockIndentDetails()));

        return dto;
    }

    public static StockIndent toEntity(StockIndentDto dto) {

        if (dto == null) {
            return null;
        }

        StockIndent entity = new StockIndent();

        entity.setStockIndentId(dto.getStockIndentId());
        entity.setFromPharmacyId(dto.getFromPharmacyId());
        entity.setToWarehouseId(dto.getToWarehouseId());
        entity.setStockIndentNo(dto.getStockIndentNo());
        entity.setStockIndentDate(dto.getStockIndentDate());
        entity.setRequestedBy(dto.getRequestedBy());
        entity.setRequestedTo(dto.getRequestedTo());
        entity.setTotalProducts(dto.getTotalProducts());
        entity.setLastUpdatedOn(dto.getLastUpdatedOn());
        entity.setStockIndentStatus(dto.getStockIndentStatus());
        entity.setStockIndentRemarks(dto.getStockIndentRemarks());
        entity.setClosureReason(dto.getClosureReason());
        entity.setCreatedBy(dto.getCreatedBy());
        entity.setCreatedAt(dto.getCreatedAt());
        entity.setModifiedBy(dto.getModifiedBy());
        entity.setModifiedAt(dto.getModifiedAt());

        if (dto.getStockIndentDetails() != null) {
            entity.setStockIndentDetails(
                    new ArrayList<>(toDetailsEntityList(dto.getStockIndentDetails(), entity)));
        }

        return entity;
    }

    // ---------------- StockIndentDetails ----------------

    public static StockIndentDetailsDto toDetailsDto(StockIndentDetails entity) {

        if (entity == null) {
            return null;
        }

        StockIndentDetailsDto dto = new StockIndentDetailsDto();

        dto.setStockIndentDetailsId(entity.getStockIndentDetailsId());

        if (entity.getStockIndent() != null) {
            dto.setStockIndentId(entity.getStockIndent().getStockIndentId());
        }

        if (entity.getProduct() != null) {
            dto.setProductId(entity.getProduct().getProductId());
            dto.setProductName(entity.getProduct().getProductName());
        }

        if (entity.getPackaging() != null) {
            dto.setPackagingId(entity.getPackaging().getPackagingId());
        }

        dto.setRequestedQty(entity.getRequestedQty());
        dto.setCreatedBy(entity.getCreatedBy());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setModifiedBy(entity.getModifiedBy());
        dto.setModifiedAt(entity.getModifiedAt());

        return dto;
    }

    public static StockIndentDetails toDetailsEntity(StockIndentDetailsDto dto) {

        if (dto == null) {
            return null;
        }

        StockIndentDetails entity = new StockIndentDetails();

        entity.setStockIndentDetailsId(dto.getStockIndentDetailsId());

        if (dto.getProductId() != null) {
            ProductDetails product = new ProductDetails();
            product.setProductId(dto.getProductId());
            entity.setProduct(product);
        }

        if (dto.getPackagingId() != null) {
            PackagingDetails packaging = new PackagingDetails();
            packaging.setPackagingId(dto.getPackagingId());
            entity.setPackaging(packaging);
        }

        entity.setRequestedQty(dto.getRequestedQty());
        entity.setCreatedBy(dto.getCreatedBy());
        entity.setCreatedAt(dto.getCreatedAt());
        entity.setModifiedBy(dto.getModifiedBy());
        entity.setModifiedAt(dto.getModifiedAt());

        return entity;
    }

    public static List<StockIndentDetailsDto> toDetailsDtoList(List<StockIndentDetails> entities) {

        if (entities == null) {
            return Collections.emptyList();
        }

        return entities.stream()
                .map(StockIndentMapper::toDetailsDto)
                .collect(Collectors.toList());
    }

    public static List<StockIndentDetails> toDetailsEntityList(List<StockIndentDetailsDto> dtos, StockIndent stockIndent) {

        if (dtos == null) {
            return Collections.emptyList();
        }

        return dtos.stream()
                .map(detailsDto -> {
                    StockIndentDetails details = toDetailsEntity(detailsDto);
                    details.setStockIndent(stockIndent);
                    return details;
                })
                .collect(Collectors.toList());
    }
}
