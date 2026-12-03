package tiameds.pharmabackend.controller.billing;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tiameds.pharmabackend.dto.billing.CustomerManagementDto;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.billing.CustomerService;

import java.util.List;

@RestController
@RequestMapping("/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    // One page of the pharmacy's customers by name. page is zero-based; size
    // defaults to 20, max 100. search ignores case, spaces and punctuation.
    @GetMapping("/allCustomer")
    public ResponseEntity<?> getAllCustomers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(
                customerService.getAllCustomers(currentUser.getUser(), page, size, search));
    }


    @GetMapping("/phone/{customerPhoneNo}")
    public ResponseEntity<?> getCustomersByPhoneNo(
            @PathVariable String customerPhoneNo,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<CustomerManagementDto> customers = customerService.getCustomersByPhoneNo(
                customerPhoneNo,
                currentUser.getUser());

        return ResponseEntity.ok(customers);
    }
}
