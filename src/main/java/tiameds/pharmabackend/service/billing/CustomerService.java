package tiameds.pharmabackend.service.billing;

import tiameds.pharmabackend.dto.billing.CustomerManagementDto;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface CustomerService {

    // By name. search matches name, phone and patient number, ignoring case,
    // spaces and punctuation.
    PageResponse<CustomerManagementDto> getAllCustomers(UserDetails user, int page, int size, String search);

    // One number can carry several customers, so every match is returned
    List<CustomerManagementDto> getCustomersByPhoneNo(String customerPhoneNo, UserDetails user);
}
