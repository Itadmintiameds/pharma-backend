package tiameds.pharmabackend.dto.purchase;

// What has already gone back to the supplier on one product + batch of a
// purchase, summed over the returns raised against it. Sent on GET
// /purchase/page only, for the purchase return picker.
public record PurchaseReturnedLineDto(
        String productId,
        String batchId,
        long returnedQuantity,
        long returnedFreeQuantity) {
}
