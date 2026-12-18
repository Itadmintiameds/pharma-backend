package tiameds.pharmabackend.service.supplier;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentDto;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentFilterOptionsDto;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentListFilter;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentListItemDto;
import tiameds.pharmabackend.dto.supplier.SupplierPaymentKpiResponse;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface SupplierPaymentService {

    SupplierPaymentDto createPayment(SupplierPaymentDto paymentDto, UserDetails user);

    List<SupplierPaymentDto> getAllPayments(UserDetails user);

    // One page of the location's supplier payments, newest first, filtered on the
    // server, each row with its purchase's details (GET /supplier-payments/page).
    PageResponse<SupplierPaymentListItemDto> getPaymentPage(
            UserDetails user, int page, int size, SupplierPaymentListFilter filter);

    // Suppliers with payments at the location (GET /supplier-payments/filter-options).
    SupplierPaymentFilterOptionsDto getPaymentFilterOptions(UserDetails user);

    List<SupplierPaymentDto> getPaymentsByPurchase(Long purchaseId, UserDetails user);

    SupplierPaymentDto getPaymentById(Long supplierPaymentId, UserDetails user);

    SupplierPaymentKpiResponse getSupplierPaymentKpis(UserDetails user);
}
