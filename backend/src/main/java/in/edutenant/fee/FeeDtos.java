package in.edutenant.fee;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class FeeDtos {

    public record FeeHeadView(Long id, String name, BigDecimal amount, boolean active) {
    }

    public record SaveFeeHeadRequest(
            @NotBlank @Size(max = 120) String name,
            @NotNull @Positive BigDecimal amount) {
    }

    public record InvoiceItemView(Long id, String description, BigDecimal amount) {
    }

    public record PaymentView(Long id, String receiptNo, BigDecimal amount, String mode,
                              String reference, LocalDate paidOn) {
    }

    public record InvoiceView(Long id, String number, String title, Long studentId, String studentName,
                              String className, LocalDate issueDate, LocalDate dueDate,
                              BigDecimal total, BigDecimal paidAmount, BigDecimal balance, String status,
                              List<InvoiceItemView> items, List<PaymentView> payments) {
    }

    public record NewInvoiceItem(@NotBlank @Size(max = 200) String description,
                                 @NotNull @Positive BigDecimal amount) {
    }

    public record CreateInvoiceRequest(
            @NotNull Long studentId,
            @Size(max = 200) String title,
            LocalDate issueDate,
            LocalDate dueDate,
            /** Either pick existing fee heads, or list your own lines, or both. */
            List<Long> feeHeadIds,
            List<NewInvoiceItem> items) {
    }

    public record RecordPaymentRequest(
            @NotNull @Positive BigDecimal amount,
            @NotNull String mode,
            @Size(max = 120) String reference,
            LocalDate paidOn) {
    }

    public record Receipt(String receiptNo, String schoolName, String studentName, String className,
                          String invoiceNumber, BigDecimal amount, String mode, String reference,
                          LocalDate paidOn, BigDecimal invoiceTotal, BigDecimal invoicePaid,
                          BigDecimal invoiceBalance) {
    }
}
