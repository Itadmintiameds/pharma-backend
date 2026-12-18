package tiameds.pharmabackend.dto.supplier;

import lombok.Data;

// Query parameters of GET /supplier/page. Every field is optional.
@Data
public class SupplierListFilter {

    // Matches supplier name, GSTIN and contact person, ignoring case, spaces
    // and punctuation.
    private String search;

    // "Active", "Inactive" or "Blocked" (any case); "All" or blank = no filter.
    // "Active" means every supplier that is not INACTIVE, the way the list
    // screen labels them.
    private String status;

    // State, exact match after trimming, as /supplier/filter-options lists it.
    private String state;
}
