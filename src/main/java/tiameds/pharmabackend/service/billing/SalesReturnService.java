package tiameds.pharmabackend.service.billing;

import tiameds.pharmabackend.dto.billing.SalesReturnDto;
import tiameds.pharmabackend.dto.billing.SalesReturnKpiResponse;
import tiameds.pharmabackend.dto.common.PageResponse;
import tiameds.pharmabackend.entity.UserDetails;
import tiameds.pharmabackend.enums.CustomerType;

import java.time.LocalDate;

public interface SalesReturnService {

    // Returns stock against an existing bill: puts it back into inventory and
    // re-derives the bill's sales return status.
    SalesReturnDto createSalesReturn(SalesReturnDto salesReturnDto, UserDetails user);

    // Newest first. search matches return no, bill no and patient name / phone,
    // ignoring case, spaces and punctuation. fromDate / toDate are inclusive
    // return dates; customerType is the bill's. Each null filter is skipped.
    PageResponse<SalesReturnDto> getAllSalesReturns(
            UserDetails user, int page, int size, String search,
            LocalDate fromDate, LocalDate toDate, CustomerType customerType);

    SalesReturnDto getSalesReturnById(Long salesReturnId, UserDetails user);

    SalesReturnKpiResponse getSalesReturnKpis(UserDetails user);
}
