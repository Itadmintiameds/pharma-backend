package tiameds.pharmabackend.service.billing;

import tiameds.pharmabackend.dto.billing.SalesReturnDto;
import tiameds.pharmabackend.dto.billing.SalesReturnKpiResponse;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.entity.UserDetails;

public interface SalesReturnService {

    // Returns stock against an existing bill: puts it back into inventory and
    // re-derives the bill's sales return status.
    SalesReturnDto createSalesReturn(SalesReturnDto salesReturnDto, UserDetails user);

    // Newest first. search matches return no, bill no and patient name / phone,
    // ignoring case, spaces and punctuation.
    PageResponse<SalesReturnDto> getAllSalesReturns(UserDetails user, int page, int size, String search);

    SalesReturnDto getSalesReturnById(Long salesReturnId, UserDetails user);

    SalesReturnKpiResponse getSalesReturnKpis(UserDetails user);
}
