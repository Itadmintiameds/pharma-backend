package tiameds.pharmabackend.controller.warehouse;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tiameds.pharmabackend.dto.warehouse.StockIndentDto;
import tiameds.pharmabackend.security.CustomUserDetails;
import tiameds.pharmabackend.service.warehouse.StockIndentService;

import java.util.List;

@RestController
@RequestMapping("/stock-indent")
@RequiredArgsConstructor
public class StockIndentController { 

    private final StockIndentService stockIndentService;

    @PreAuthorize("@access.has('STOCK_INDENT/STOCK_INDENT/CREATE')")
    @PostMapping("/create")
    public ResponseEntity<?> createStockIndent(
            @RequestBody StockIndentDto stockIndentDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        StockIndentDto response = stockIndentService.createStockIndent(
                stockIndentDto,
                currentUser.getUser());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    @PreAuthorize("@access.has('STOCK_INDENT/STOCK_INDENT/VIEW')")
    @GetMapping("/getAll")
    public ResponseEntity<?> getAllStockIndents(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<StockIndentDto> stockIndents =
                stockIndentService.getAllStockIndents(currentUser.getUser());

        return ResponseEntity.ok(stockIndents);
    }


    @PreAuthorize("@access.has('STOCK_INDENT/STOCK_INDENT/VIEW')")
    @GetMapping("/getById/{stockIndentId}")
    public ResponseEntity<?> getStockIndentById(
            @PathVariable Long stockIndentId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        StockIndentDto stockIndent =
                stockIndentService.getStockIndentById(stockIndentId, currentUser.getUser());

        return ResponseEntity.ok(stockIndent);
    }


    // Closes a stock indent. Read from the body: closureReason.
    @PreAuthorize("@access.has('STOCK_INDENT/STOCK_INDENT/EDIT')")
    @PutMapping("/{stockIndentId}/close")
    public ResponseEntity<?> closeStockIndent(
            @PathVariable Long stockIndentId,
            @RequestBody StockIndentDto stockIndentDto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        if (currentUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        StockIndentDto response = stockIndentService.closeStockIndent(
                stockIndentId,
                stockIndentDto,
                currentUser.getUser());

        return ResponseEntity.ok(response);
    }
}
