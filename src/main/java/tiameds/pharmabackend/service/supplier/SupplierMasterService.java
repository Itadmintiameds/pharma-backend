package tiameds.pharmabackend.service.supplier;

import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.dto.supplier.SupplierDuplicateCheckResponse;
import tiameds.pharmabackend.dto.supplier.SupplierFilterOptionsDto;
import tiameds.pharmabackend.dto.supplier.SupplierListFilter;
import tiameds.pharmabackend.dto.supplier.SupplierMasterDto;
import tiameds.pharmabackend.entity.UserDetails;

import java.util.List;

public interface SupplierMasterService {

    SupplierMasterDto createSupplier( SupplierMasterDto supplierDto, UserDetails user);

    List<SupplierMasterDto> getAllSuppliers(UserDetails user);

    // One page of the current pharmacy's / warehouse's suppliers, filtered on the
    // server (GET /supplier/page).
    PageResponse<SupplierMasterDto> getSupplierPage(
            UserDetails user, int page, int size, SupplierListFilter filter);

    // Distinct states of the location's suppliers (GET /supplier/filter-options).
    SupplierFilterOptionsDto getSupplierFilterOptions(UserDetails user);

    SupplierMasterDto getSupplierById(Long supplierId, UserDetails user);

    SupplierMasterDto updateSupplier(Long supplierId, SupplierMasterDto supplierDto, UserDetails user);

    SupplierDuplicateCheckResponse checkDuplicateSupplier(SupplierMasterDto supplierDto, UserDetails user);
}
