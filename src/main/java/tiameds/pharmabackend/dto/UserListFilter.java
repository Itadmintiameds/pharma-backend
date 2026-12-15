package tiameds.pharmabackend.dto;

import lombok.Data;

// Query parameters of GET /user/page. Every field is optional.
@Data
public class UserListFilter {

    // Matches full name, email and employee id, ignoring case, spaces and
    // punctuation.
    private String search;

    // Stored role name, e.g. "ADMIN", as /user/filter-options lists it.
    private String role;

    // Pharmacy city: the user must work at a pharmacy in it.
    private String location;

    // "Active" or "Inactive". A user with no status counts as Inactive.
    private String status;

    // "asc" or "desc" sorts by full name; anything else keeps the default
    // order (by user id).
    private String sort;
}
