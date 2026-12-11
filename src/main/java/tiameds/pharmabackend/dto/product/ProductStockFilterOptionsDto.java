package tiameds.pharmabackend.dto.product;

import java.util.List;

// Choices for the category and manufacturer filters of the stock-summary list:
// what the products at the current location actually carry, sorted by name.
public record ProductStockFilterOptionsDto(
        List<CategoryOption> categories,
        List<String> manufacturers) {

    public record CategoryOption(Long productCategoryId, String productCategoryName) {
    }
}
