package tiameds.pharmabackend.dto;

import java.util.List;

// Choices for the role and location filters of the user list: the role names
// and pharmacy cities in use by the users the caller can see, sorted.
public record UserFilterOptionsDto(List<String> roles, List<String> locations) {
}
