package tiameds.pharmabackend.dto.warehouse;

import tiameds.pharmabackend.enums.LocationType;

import java.util.List;

// Dropdown choices for GET /warehouse/distribution/warehouse/list: every store
// that appears as a source / destination in the caller's transfer list.
public record WarehouseDistributionFilterOptionsDto(
        List<StoreOption> sourceStores,
        List<StoreOption> destinationStores) {

    // name is null when the warehouse / pharmacy row no longer exists.
    public record StoreOption(LocationType type, String id, String name) {
    }
}
