package tiameds.pharmabackend.dto.billing;

import lombok.Data;
import tiameds.pharmabackend.enums.CustomerType;
import tiameds.pharmabackend.enums.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Aggregated billing metrics for the selected pharmacy's dashboards. */
@Data
public class BillingDashboardSummaryDto {

    private Today today;
    private SalesOverview salesOverview;

    @Data
    public static class Today {
        private long billCount;
        private BigDecimal revenue;
        // Count of all pharmacy bills that remain PARTIAL or UNPAID, regardless of age.
        private long pendingPayments;
    }

    @Data
    public static class SalesOverview {
        // Daily values cover the last 30 calendar days, including today.
        private List<DailySales> salesByDay = new ArrayList<>();
        // Payment status and patient type distributions cover all bills in this pharmacy.
        private List<PaymentStatus> paymentStatus = new ArrayList<>();
        private List<PatientVisit> patientVisits = new ArrayList<>();
    }

    @Data
    public static class DailySales {
        private LocalDate date;
        private BigDecimal sales;
        private long billCount;
    }

    @Data
    public static class PaymentStatus {
        private PaymentType status;
        private String label;
        private long count;
    }

    @Data
    public static class PatientVisit {
        private CustomerType customerType;
        private String label;
        private long count;
    }
}
