package in.edutenant.fee;

import in.edutenant.security.AppPrincipal;
import in.edutenant.security.Caller;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class FeeController {

    private final FeeService feeService;

    public FeeController(FeeService feeService) {
        this.feeService = feeService;
    }

    @GetMapping("/fee-heads")
    public List<FeeDtos.FeeHeadView> feeHeads(@Caller AppPrincipal caller) {
        return feeService.listFeeHeads(caller);
    }

    @PostMapping("/fee-heads")
    public FeeDtos.FeeHeadView createFeeHead(@Caller AppPrincipal caller,
                                             @Valid @RequestBody FeeDtos.SaveFeeHeadRequest request) {
        return feeService.createFeeHead(caller, request);
    }

    @DeleteMapping("/fee-heads/{id}")
    public Map<String, String> retireFeeHead(@Caller AppPrincipal caller, @PathVariable Long id) {
        feeService.retireFeeHead(caller, id);
        return Map.of("status", "fee head retired");
    }

    @GetMapping("/invoices")
    public List<FeeDtos.InvoiceView> invoices(@Caller AppPrincipal caller,
                                              @RequestParam(required = false) Long studentId) {
        return feeService.listInvoices(caller, studentId);
    }

    @GetMapping("/invoices/{id}")
    public FeeDtos.InvoiceView invoice(@Caller AppPrincipal caller, @PathVariable Long id) {
        return feeService.getInvoice(caller, id);
    }

    @PostMapping("/invoices")
    public FeeDtos.InvoiceView createInvoice(@Caller AppPrincipal caller,
                                             @Valid @RequestBody FeeDtos.CreateInvoiceRequest request) {
        return feeService.createInvoice(caller, request);
    }

    @PostMapping("/invoices/{id}/cancel")
    public FeeDtos.InvoiceView cancelInvoice(@Caller AppPrincipal caller, @PathVariable Long id) {
        return feeService.cancelInvoice(caller, id);
    }

    @PostMapping("/invoices/{id}/payments")
    public FeeDtos.Receipt recordPayment(@Caller AppPrincipal caller, @PathVariable Long id,
                                         @Valid @RequestBody FeeDtos.RecordPaymentRequest request) {
        return feeService.recordPayment(caller, id, request);
    }

    @GetMapping("/payments/{id}/receipt")
    public FeeDtos.Receipt receipt(@Caller AppPrincipal caller, @PathVariable Long id) {
        return feeService.receipt(caller, id);
    }
}
