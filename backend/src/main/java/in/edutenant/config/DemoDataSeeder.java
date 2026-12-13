package in.edutenant.config;

import in.edutenant.academic.*;
import in.edutenant.common.*;
import in.edutenant.fee.*;
import in.edutenant.notice.Notice;
import in.edutenant.notice.NoticeRepository;
import in.edutenant.school.School;
import in.edutenant.school.SchoolRepository;
import in.edutenant.student.*;
import in.edutenant.user.AppUser;
import in.edutenant.user.AppUserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the platform owner, and (when SEED_DEMO_DATA is true) two demo schools
 * so every role and the privacy rules can be tried immediately.
 * Runs only when the database is empty, so it never touches real data.
 *
 * It runs while the application is still starting, before the web server begins
 * answering requests — otherwise someone opening the page the instant it starts could
 * be told their password is wrong simply because the accounts were still being written.
 */
@Component
public class DemoDataSeeder {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final SchoolRepository schools;
    private final AppUserRepository users;
    private final AcademicYearRepository years;
    private final SchoolClassRepository classes;
    private final StudentRepository students;
    private final ParentLinkRepository parentLinks;
    private final FeeHeadRepository feeHeads;
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository invoiceItems;
    private final PaymentRepository payments;
    private final NoticeRepository notices;
    private final PasswordEncoder encoder;
    private final StartupState startup;

    @Value("${app.seed.demo-data}") private boolean seedDemo;
    @Value("${app.superadmin.email}") private String ownerEmail;
    @Value("${app.superadmin.password}") private String ownerPassword;
    @Value("${app.superadmin.name}") private String ownerName;

    public DemoDataSeeder(SchoolRepository schools, AppUserRepository users, AcademicYearRepository years,
                          SchoolClassRepository classes, StudentRepository students, ParentLinkRepository parentLinks,
                          FeeHeadRepository feeHeads, InvoiceRepository invoices, InvoiceItemRepository invoiceItems,
                          PaymentRepository payments, NoticeRepository notices, PasswordEncoder encoder, StartupState startup) {
        this.schools = schools;
        this.users = users;
        this.years = years;
        this.classes = classes;
        this.students = students;
        this.parentLinks = parentLinks;
        this.feeHeads = feeHeads;
        this.invoices = invoices;
        this.invoiceItems = invoiceItems;
        this.payments = payments;
        this.notices = notices;
        this.encoder = encoder;
        this.startup = startup;
    }

    @Transactional
    @EventListener(ContextRefreshedEvent.class)
    public void seedOnStartup() {
        try {
            if (!users.existsByEmailIgnoreCase(ownerEmail)) {
                AppUser owner = user(null, ownerEmail, ownerPassword, ownerName, Role.SUPER_ADMIN);
                log.info("Created platform owner login: {}", owner.getEmail());
            }
            if (seedDemo && schools.count() == 0) {
                log.info("Seeding demo data (set SEED_DEMO_DATA=false to skip)");
                seedSunrise();
                seedGreenwood();
                log.info("Demo data ready");
            }
        } finally {
            // Either way the app is now as ready as it is going to get, and the health
            // check should say so rather than leaving a waiting script hanging.
            startup.markReady();
        }
    }

    private void seedSunrise() {
        School school = school("Sunrise Public School", "SPS", "MG Road, Bengaluru", "+91 80 1234 5678");

        user(school.getId(), "admin@sunrise.test", "Test@12345", "Anita Rao", Role.SCHOOL_ADMIN);
        AppUser teacher = user(school.getId(), "teacher@sunrise.test", "Test@12345", "Ravi Sharma", Role.TEACHER);
        user(school.getId(), "teacher2@sunrise.test", "Test@12345", "Meera Nair", Role.TEACHER);
        AppUser parentA = user(school.getId(), "parent.aarav@sunrise.test", "Test@12345", "Suresh Patel", Role.PARENT);
        AppUser parentD = user(school.getId(), "parent.diya@sunrise.test", "Test@12345", "Lakshmi Iyer", Role.PARENT);

        AcademicYear year = year(school.getId(), "2026-27", LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31));
        SchoolClass c5 = schoolClass(school.getId(), year.getId(), "Class 5", "A", teacher.getId());
        SchoolClass c6 = schoolClass(school.getId(), year.getId(), "Class 6", "A", null);

        Student aarav = student(school.getId(), c5.getId(), "ADM-2026-001", "Aarav Patel", "1", "Suresh Patel");
        Student diya = student(school.getId(), c6.getId(), "ADM-2026-002", "Diya Iyer", "1", "Lakshmi Iyer");
        student(school.getId(), c5.getId(), "ADM-2026-003", "Ishaan Gupta", "2", "Rakesh Gupta");

        link(school.getId(), parentA.getId(), aarav.getId());
        link(school.getId(), parentD.getId(), diya.getId());

        feeHead(school.getId(), "Term 1 tuition", new BigDecimal("15000.00"));
        feeHead(school.getId(), "Transport", new BigDecimal("4000.00"));

        Invoice invoice = invoice(school.getId(), aarav.getId(), "INV-0001", "Term 1 tuition 2026-27",
                new BigDecimal("15000.00"));
        payment(school.getId(), invoice, aarav.getId(), "RCP-0001", new BigDecimal("10000.00"));

        notice(school.getId(), "Annual day on 20 December",
                "The annual day will be held in the school hall at 5 pm. All parents are welcome.",
                NoticeAudience.WHOLE_SCHOOL, null, teacher.getId());
        notice(school.getId(), "Class 5 maths test on Monday",
                "Chapters 3 and 4. Please bring your geometry box.",
                NoticeAudience.CLASS, c5.getId(), teacher.getId());
    }

    /** A second school, so cross-school isolation can be seen and tested. */
    private void seedGreenwood() {
        School school = school("Greenwood Academy", "GWA", "Whitefield, Bengaluru", "+91 80 8765 4321");
        user(school.getId(), "admin@greenwood.test", "Test@12345", "Vikram Shah", Role.SCHOOL_ADMIN);
        AcademicYear year = year(school.getId(), "2026-27", LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31));
        SchoolClass c5 = schoolClass(school.getId(), year.getId(), "Class 5", "A", null);
        student(school.getId(), c5.getId(), "GWA-001", "Kabir Singh", "1", "Harpreet Singh");
        feeHead(school.getId(), "Term 1 tuition", new BigDecimal("18000.00"));
    }

    // ---- small helpers -------------------------------------------------

    private School school(String name, String code, String address, String phone) {
        School s = new School();
        s.setName(name);
        s.setCode(code);
        s.setAddress(address);
        s.setPhone(phone);
        return schools.save(s);
    }

    private AppUser user(Long schoolId, String email, String password, String name, Role role) {
        AppUser u = new AppUser();
        u.setSchoolId(schoolId);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        u.setFullName(name);
        u.setRole(role);
        return users.save(u);
    }

    private AcademicYear year(Long schoolId, String name, LocalDate from, LocalDate to) {
        AcademicYear y = new AcademicYear();
        y.setSchoolId(schoolId);
        y.setName(name);
        y.setStartDate(from);
        y.setEndDate(to);
        y.setCurrent(true);
        return years.save(y);
    }

    private SchoolClass schoolClass(Long schoolId, Long yearId, String name, String section, Long teacherId) {
        SchoolClass c = new SchoolClass();
        c.setSchoolId(schoolId);
        c.setAcademicYearId(yearId);
        c.setName(name);
        c.setSection(section);
        c.setTeacherUserId(teacherId);
        return classes.save(c);
    }

    private Student student(Long schoolId, Long classId, String admissionNo, String name,
                            String rollNo, String guardian) {
        Student s = new Student();
        s.setSchoolId(schoolId);
        s.setClassId(classId);
        s.setAdmissionNo(admissionNo);
        s.setFullName(name);
        s.setRollNo(rollNo);
        s.setGuardianName(guardian);
        return students.save(s);
    }

    private void link(Long schoolId, Long parentUserId, Long studentId) {
        ParentLink l = new ParentLink();
        l.setSchoolId(schoolId);
        l.setParentUserId(parentUserId);
        l.setStudentId(studentId);
        parentLinks.save(l);
    }

    private void feeHead(Long schoolId, String name, BigDecimal amount) {
        FeeHead f = new FeeHead();
        f.setSchoolId(schoolId);
        f.setName(name);
        f.setAmount(amount);
        feeHeads.save(f);
    }

    private Invoice invoice(Long schoolId, Long studentId, String number, String title, BigDecimal total) {
        Invoice i = new Invoice();
        i.setSchoolId(schoolId);
        i.setStudentId(studentId);
        i.setNumber(number);
        i.setTitle(title);
        i.setIssueDate(LocalDate.now());
        i.setDueDate(LocalDate.now().plusDays(30));
        i.setTotal(total);
        i.setStatus(InvoiceStatus.UNPAID);
        Invoice saved = invoices.save(i);

        InvoiceItem item = new InvoiceItem();
        item.setSchoolId(schoolId);
        item.setInvoiceId(saved.getId());
        item.setDescription(title);
        item.setAmount(total);
        invoiceItems.save(item);
        return saved;
    }

    private void payment(Long schoolId, Invoice invoice, Long studentId, String receiptNo, BigDecimal amount) {
        Payment p = new Payment();
        p.setSchoolId(schoolId);
        p.setInvoiceId(invoice.getId());
        p.setStudentId(studentId);
        p.setReceiptNo(receiptNo);
        p.setAmount(amount);
        p.setMode(PaymentMode.CASH);
        p.setPaidOn(LocalDate.now());
        p.setReceivedByUserId(users.findByEmailIgnoreCase("admin@sunrise.test").orElseThrow().getId());
        payments.save(p);

        invoice.setPaidAmount(amount);
        invoice.setStatus(amount.compareTo(invoice.getTotal()) >= 0 ? InvoiceStatus.PAID : InvoiceStatus.PARTIAL);
        invoices.save(invoice);
    }

    private void notice(Long schoolId, String title, String body, NoticeAudience audience,
                        Long classId, Long authorId) {
        Notice n = new Notice();
        n.setSchoolId(schoolId);
        n.setTitle(title);
        n.setBody(body);
        n.setAudience(audience);
        n.setClassId(classId);
        n.setCreatedByUserId(authorId);
        notices.save(n);
    }
}
