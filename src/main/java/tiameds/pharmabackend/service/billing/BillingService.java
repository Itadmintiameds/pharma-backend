package tiameds.pharmabackend.service.billing;

import org.springframework.web.multipart.MultipartFile;
import tiameds.pharmabackend.dto.billing.BillingDashboardSummaryDto;
import tiameds.pharmabackend.dto.billing.BillingDto;
import tiameds.pharmabackend.dto.billing.BillingPaymentDto;
import tiameds.pharmabackend.dto.billing.PrescriptionUploadDto;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface BillingService {

    BillingDto createBilling(BillingDto billingDto, UserDetails user);

    // Newest first. search matches bill no, OP/IP no, patient name / phone /
    // number and doctor name, ignoring case, spaces and punctuation.
    PageResponse<BillingDto> getAllBillings(UserDetails user, int page, int size, String search);

    // Pharmacy-scoped dashboard aggregates; does not load or paginate bill records.
    BillingDashboardSummaryDto getDashboardSummary(UserDetails user);

    List<BillingDto> getAllBillingsByPhoneNumber(String phoneNo, UserDetails user);

    // Exact bill-number lookup scoped to the user's selected pharmacy.
    BillingDto getBillingByBillNo(String billNo, UserDetails user);

    BillingDto getBillingById(Long billingId, UserDetails user);

    BillingDto updateBilling(Long billingId, BillingDto billingDto, UserDetails user);

    void deleteBilling(Long billingId, UserDetails user);

    // Records one more receipt against an existing bill and re-derives its status
    BillingDto addPayment(Long billingId, BillingPaymentDto paymentDto, UserDetails user);

    PrescriptionUploadDto uploadPrescription(Long billingId, MultipartFile file, UserDetails user);
}
