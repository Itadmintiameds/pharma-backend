package tiameds.pharmabackend.dto.supplier;

import java.util.List;

// Choices for the supplier filter of the supplier payment list: the suppliers
// that have at least one payment at the current pharmacy or warehouse, sorted
// by name.
public record SupplierPaymentFilterOptionsDto(List<SupplierOption> suppliers) {

    public record SupplierOption(Long supplierId, String supplierName) {
    }
}
