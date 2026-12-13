package in.edutenant.fee;

import in.edutenant.academic.SchoolClassRepository;
import in.edutenant.common.ApiException;
import in.edutenant.common.InvoiceStatus;
import in.edutenant.common.PaymentMode;
import in.edutenant.common.Role;
import in.edutenant.school.SchoolRepository;
import in.edutenant.security.AppPrincipal;
import in.edutenant.student.Student;
import in.edutenant.student.StudentRepository;
import in.edutenant.tenant.AccessGuard;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeeService {

    private final FeeHeadRepository feeHeads;
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository invoiceItems;
    private final PaymentRepository payments;
    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final SchoolRepository schools;
    private final AccessGuard guard;

    public FeeService(FeeHeadRepository feeHeads, InvoiceRepository invoices, InvoiceItemRepository invoiceItems,
                      PaymentRepository payments, StudentRepository students, SchoolClassRepository classes,
                      SchoolRepository schools, AccessGuard guard) {
        this.feeHeads = feeHeads;
        this.invoices = invoices;
        this.invoiceItems = invoiceItems;
        this.payments = payments;
        this.students = students;
        this.classes = classes;
        this.schools = schools;
        this.guard = guard;
    }

    // ----- fee heads -----

    @Transactional(readOnly = true)
    public List<FeeDtos.FeeHeadView> listFeeHeads(AppPrincipal caller) {
        guard.requireSchoolStaff(caller);
        return feeHeads.findBySchoolIdAndActiveTrueOrderByNameAsc(guard.schoolOf(caller)).stream()
                .map(f -> new FeeDtos.FeeHeadView(f.getId(), f.getName(), f.getAmount(), f.isActive()))
                .toList();
    }

    @Transactional
    public FeeDtos.FeeHeadView createFeeHead(AppPrincipal caller, FeeDtos.SaveFeeHeadRequest request) {
        requireAdmin(caller);
        FeeHead head = new FeeHead();
        head.setSchoolId(guard.schoolOf(caller));
        head.setName(request.name().trim());
        head.setAmount(request.amount());
        FeeHead saved = feeHeads.save(head);
        return new FeeDtos.FeeHeadView(saved.getId(), saved.getName(), saved.getAmount(), saved.isActive());
    }

    @Transactional
    public void retireFeeHead(AppPrincipal caller, Long id) {
        requireAdmin(caller);
        FeeHead head = feeHeads.findByIdAndSchoolId(id, guard.schoolOf(caller))
                .orElseThrow(() -> ApiException.notFound("Fee head"));
        head.setActive(false);
        feeHeads.save(head);
    }

    // ----- invoices -----

    /** An admin sees every bill in the school; a parent sees only their own children's bills. */
    @Transactional(readOnly = true)
    public List<FeeDtos.InvoiceView> listInvoices(AppPrincipal caller, Long studentId) {
        Long schoolId = guard.schoolOf(caller);
        List<Invoice> found = new ArrayList<>();
        if (studentId != null) {
            guard.requireStudent(caller, studentId);
            found.addAll(invoices.findBySchoolIdAndStudentIdOrderByIssueDateDescIdDesc(schoolId, studentId));
        } else if (caller.getRole() == Role.PARENT) {
            for (Long childId : guard.childrenOf(caller)) {
                found.addAll(invoices.findBySchoolIdAndStudentIdOrderByIssueDateDescIdDesc(schoolId, childId));
            }
        } else if (caller.getRole() == Role.TEACHER) {
            throw ApiException.forbidden("Fee records are not part of a teacher's account");
        } else {
            found.addAll(invoices.findBySchoolIdOrderByIssueDateDescIdDesc(schoolId));
        }
        return found.stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public FeeDtos.InvoiceView getInvoice(AppPrincipal caller, Long invoiceId) {
        return toView(loadInvoiceForCaller(caller, invoiceId));
    }

    @Transactional
    public FeeDtos.InvoiceView createInvoice(AppPrincipal caller, FeeDtos.CreateInvoiceRequest request) {
        requireAdmin(caller);
        Long schoolId = guard.schoolOf(caller);
        Student student = students.findByIdAndSchoolId(request.studentId(), schoolId)
                .orElseThrow(() -> ApiException.notFound("Student"));

        List<FeeDtos.NewInvoiceItem> lines = new ArrayList<>();
        if (request.feeHeadIds() != null) {
            for (Long headId : request.feeHeadIds()) {
                FeeHead head = feeHeads.findByIdAndSchoolId(headId, schoolId)
                        .orElseThrow(() -> ApiException.notFound("Fee head " + headId));
                lines.add(new FeeDtos.NewInvoiceItem(head.getName(), head.getAmount()));
            }
        }
        if (request.items() != null) {
            lines.addAll(request.items());
        }
        if (lines.isEmpty()) {
            throw ApiException.badRequest("Add at least one fee line to the bill");
        }

        BigDecimal total = lines.stream()
                .map(FeeDtos.NewInvoiceItem::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDate issue = request.issueDate() == null ? LocalDate.now() : request.issueDate();

        Invoice invoice = new Invoice();
        invoice.setSchoolId(schoolId);
        invoice.setStudentId(student.getId());
        invoice.setNumber(nextNumber("INV", invoices.countBySchoolId(schoolId)));
        invoice.setTitle(request.title() == null || request.title().isBlank() ? "School fees" : request.title().trim());
        invoice.setIssueDate(issue);
        invoice.setDueDate(request.dueDate() == null ? issue.plusDays(15) : request.dueDate());
        invoice.setTotal(total);
        invoice.setPaidAmount(BigDecimal.ZERO);
        invoice.setStatus(InvoiceStatus.UNPAID);
        Invoice saved = invoices.save(invoice);

        for (FeeDtos.NewInvoiceItem line : lines) {
            InvoiceItem item = new InvoiceItem();
            item.setSchoolId(schoolId);
            item.setInvoiceId(saved.getId());
            item.setDescription(line.description().trim());
            item.setAmount(line.amount());
            invoiceItems.save(item);
        }
        return toView(saved);
    }

    @Transactional
    public FeeDtos.InvoiceView cancelInvoice(AppPrincipal caller, Long invoiceId) {
        requireAdmin(caller);
        Invoice invoice = invoices.findByIdAndSchoolId(invoiceId, guard.schoolOf(caller))
                .orElseThrow(() -> ApiException.notFound("Bill"));
        if (invoice.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw ApiException.badRequest("This bill already has a payment against it, so it cannot be cancelled");
        }
        invoice.setStatus(InvoiceStatus.CANCELLED);
        return toView(invoices.save(invoice));
    }

    // ----- payments -----

    @Transactional
    public FeeDtos.Receipt recordPayment(AppPrincipal caller, Long invoiceId, FeeDtos.RecordPaymentRequest request) {
        requireAdmin(caller);
        Long schoolId = guard.schoolOf(caller);
        Invoice invoice = invoices.findByIdAndSchoolId(invoiceId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Bill"));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw ApiException.badRequest("This bill was cancelled");
        }
        BigDecimal balance = invoice.balance();
        if (request.amount().compareTo(balance) > 0) {
            throw ApiException.badRequest("That is more than the " + balance + " still due on this bill");
        }

        Payment payment = new Payment();
        payment.setSchoolId(schoolId);
        payment.setInvoiceId(invoice.getId());
        payment.setStudentId(invoice.getStudentId());
        payment.setReceiptNo(nextNumber("RCP", payments.countBySchoolId(schoolId)));
        payment.setAmount(request.amount());
        payment.setMode(parseMode(request.mode()));
        payment.setReference(request.reference());
        payment.setPaidOn(request.paidOn() == null ? LocalDate.now() : request.paidOn());
        payment.setReceivedByUserId(caller.getUserId());
        Payment savedPayment = payments.save(payment);

        invoice.setPaidAmount(invoice.getPaidAmount().add(request.amount()));
        invoice.setStatus(invoice.balance().compareTo(BigDecimal.ZERO) <= 0
                ? InvoiceStatus.PAID : InvoiceStatus.PARTIAL);
        Invoice savedInvoice = invoices.save(invoice);

        return receiptFor(savedPayment, savedInvoice);
    }

    @Transactional(readOnly = true)
    public FeeDtos.Receipt receipt(AppPrincipal caller, Long paymentId) {
        Long schoolId = guard.schoolOf(caller);
        Payment payment = payments.findByIdAndSchoolId(paymentId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Receipt"));
        // A parent may only open a receipt for their own child.
        guard.requireStudent(caller, payment.getStudentId());
        Invoice invoice = invoices.findByIdAndSchoolId(payment.getInvoiceId(), schoolId)
                .orElseThrow(() -> ApiException.notFound("Bill"));
        return receiptFor(payment, invoice);
    }

    // ----- helpers -----

    private FeeDtos.Receipt receiptFor(Payment payment, Invoice invoice) {
        Student student = students.findByIdAndSchoolId(invoice.getStudentId(), invoice.getSchoolId())
                .orElseThrow(() -> ApiException.notFound("Student"));
        String schoolName = schools.findById(invoice.getSchoolId()).map(s -> s.getName()).orElse("");
        return new FeeDtos.Receipt(payment.getReceiptNo(), schoolName, student.getFullName(),
                classNameOf(student), invoice.getNumber(), payment.getAmount(), payment.getMode().name(),
                payment.getReference(), payment.getPaidOn(), invoice.getTotal(), invoice.getPaidAmount(),
                invoice.balance());
    }

    private Invoice loadInvoiceForCaller(AppPrincipal caller, Long invoiceId) {
        Invoice invoice = invoices.findByIdAndSchoolId(invoiceId, guard.schoolOf(caller))
                .orElseThrow(() -> ApiException.notFound("Bill"));
        if (caller.getRole() == Role.PARENT) {
            guard.requireStudent(caller, invoice.getStudentId());
        } else if (caller.getRole() == Role.TEACHER) {
            throw ApiException.forbidden("Fee records are not part of a teacher's account");
        }
        return invoice;
    }

    private FeeDtos.InvoiceView toView(Invoice invoice) {
        Student student = students.findByIdAndSchoolId(invoice.getStudentId(), invoice.getSchoolId()).orElse(null);
        List<FeeDtos.InvoiceItemView> items = invoiceItems
                .findBySchoolIdAndInvoiceId(invoice.getSchoolId(), invoice.getId()).stream()
                .map(i -> new FeeDtos.InvoiceItemView(i.getId(), i.getDescription(), i.getAmount()))
                .toList();
        List<FeeDtos.PaymentView> paid = payments
                .findBySchoolIdAndInvoiceIdOrderByPaidOnAsc(invoice.getSchoolId(), invoice.getId()).stream()
                .map(p -> new FeeDtos.PaymentView(p.getId(), p.getReceiptNo(), p.getAmount(),
                        p.getMode().name(), p.getReference(), p.getPaidOn()))
                .toList();
        return new FeeDtos.InvoiceView(invoice.getId(), invoice.getNumber(), invoice.getTitle(),
                invoice.getStudentId(), student == null ? null : student.getFullName(),
                student == null ? null : classNameOf(student),
                invoice.getIssueDate(), invoice.getDueDate(), invoice.getTotal(), invoice.getPaidAmount(),
                invoice.balance(), invoice.getStatus().name(), items, paid);
    }

    private String classNameOf(Student student) {
        if (student.getClassId() == null) {
            return null;
        }
        return classes.findByIdAndSchoolId(student.getClassId(), student.getSchoolId())
                .map(c -> (c.getName() + " " + c.getSection()).trim()).orElse(null);
    }

    private void requireAdmin(AppPrincipal caller) {
        if (caller.getRole() != Role.SCHOOL_ADMIN) {
            throw ApiException.forbidden("Only a school administrator can change fee records");
        }
        guard.schoolOf(caller);
    }

    private String nextNumber(String prefix, long existing) {
        return String.format("%s-%04d", prefix, existing + 1);
    }

    private PaymentMode parseMode(String mode) {
        try {
            return PaymentMode.valueOf(mode.trim().toUpperCase().replace(' ', '_'));
        } catch (Exception ex) {
            throw ApiException.badRequest("Unknown payment mode: " + mode);
        }
    }
}
