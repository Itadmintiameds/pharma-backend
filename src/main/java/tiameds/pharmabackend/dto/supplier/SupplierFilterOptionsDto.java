package tiameds.pharmabackend.dto.supplier;

import java.util.List;

// Choices for the state filter of the supplier list: the states the current
// pharmacy's or warehouse's suppliers are in, sorted.
public record SupplierFilterOptionsDto(List<String> states) {
}
