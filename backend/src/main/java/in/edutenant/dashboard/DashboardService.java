package in.edutenant.dashboard;

import in.edutenant.academic.SchoolClass;
import in.edutenant.academic.SchoolClassRepository;
import in.edutenant.attendance.AttendanceRepository;
import in.edutenant.common.AttendanceStatus;
import in.edutenant.common.InvoiceStatus;
import in.edutenant.common.Role;
import in.edutenant.fee.Invoice;
import in.edutenant.fee.InvoiceRepository;
import in.edutenant.school.School;
import in.edutenant.school.SchoolRepository;
import in.edutenant.security.AppPrincipal;
import in.edutenant.student.Student;
import in.edutenant.student.StudentRepository;
import in.edutenant.tenant.AccessGuard;
import in.edutenant.user.AppUserRepository;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final SchoolRepository schools;
    private final AppUserRepository users;
    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final AttendanceRepository attendance;
    private final InvoiceRepository invoices;
    private final AccessGuard guard;

    public DashboardService(SchoolRepository schools, AppUserRepository users, StudentRepository students,
                            SchoolClassRepository classes, AttendanceRepository attendance,
                            InvoiceRepository invoices, AccessGuard guard) {
        this.schools = schools;
        this.users = users;
        this.students = students;
        this.classes = classes;
        this.attendance = attendance;
        this.invoices = invoices;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public DashboardDtos.Dashboard forCaller(AppPrincipal caller) {
        return switch (caller.getRole()) {
            case SUPER_ADMIN -> platformOwner();
            case SCHOOL_ADMIN -> schoolAdmin(caller);
            case TEACHER -> teacher(caller);
            case PARENT -> parent(caller);
        };
    }

    private DashboardDtos.Dashboard platformOwner() {
        List<School> all = schools.findAllByOrderByNameAsc();
        long totalStudents = 0;
        List<DashboardDtos.SchoolLine> lines = new ArrayList<>();
        for (School s : all) {
            long count = students.countBySchoolIdAndActiveTrue(s.getId());
            totalStudents += count;
            lines.add(new DashboardDtos.SchoolLine(s.getId(), s.getName(), s.getCode(), count, s.isActive()));
        }
        List<DashboardDtos.Tile> tiles = List.of(
                new DashboardDtos.Tile("Schools", String.valueOf(all.size()), "on the platform"),
                new DashboardDtos.Tile("Students", String.valueOf(totalStudents), "across all schools"),
                new DashboardDtos.Tile("Active schools",
                        String.valueOf(all.stream().filter(School::isActive).count()), "switched on"));
        return new DashboardDtos.Dashboard(Role.SUPER_ADMIN.name(), "EduTenant", tiles,
                List.of(), List.of(), lines, Map.of());
    }

    private DashboardDtos.Dashboard schoolAdmin(AppPrincipal caller) {
        Long schoolId = guard.schoolOf(caller);
        LocalDate today = LocalDate.now();

        long studentCount = students.countBySchoolIdAndActiveTrue(schoolId);
        long classCount = classes.countBySchoolId(schoolId);
        long teacherCount = users.countBySchoolIdAndRole(schoolId, Role.TEACHER);
        long parentCount = users.countBySchoolIdAndRole(schoolId, Role.PARENT);
        long presentToday = attendance.countBySchoolIdAndOnDateAndStatus(schoolId, today, AttendanceStatus.PRESENT);
        long absentToday = attendance.countBySchoolIdAndOnDateAndStatus(schoolId, today, AttendanceStatus.ABSENT);
        BigDecimal outstanding = orZero(invoices.totalOutstanding(schoolId));
        BigDecimal collected = orZero(invoices.totalCollected(schoolId));

        List<DashboardDtos.Tile> tiles = List.of(
                new DashboardDtos.Tile("Students", String.valueOf(studentCount), "on the roll"),
                new DashboardDtos.Tile("Classes", String.valueOf(classCount), "this year"),
                new DashboardDtos.Tile("Present today", String.valueOf(presentToday),
                        absentToday + " marked absent"),
                new DashboardDtos.Tile("Fees due", rupees(outstanding), "still to collect"),
                new DashboardDtos.Tile("Fees collected", rupees(collected), "received so far"));

        List<DashboardDtos.ClassLine> classLines = new ArrayList<>();
        for (SchoolClass c : classes.findBySchoolIdOrderByNameAscSectionAsc(schoolId)) {
            classLines.add(classLine(schoolId, c, today));
        }

        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("teacherCount", teacherCount);
        extra.put("parentCount", parentCount);
        extra.put("overdueInvoices", invoices
                .findBySchoolIdAndStatusInOrderByDueDateAsc(schoolId, List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIAL))
                .stream().filter(i -> i.getDueDate() != null && i.getDueDate().isBefore(today)).count());

        return new DashboardDtos.Dashboard(Role.SCHOOL_ADMIN.name(), schoolName(schoolId), tiles,
                classLines, List.of(), List.of(), extra);
    }

    private DashboardDtos.Dashboard teacher(AppPrincipal caller) {
        Long schoolId = guard.schoolOf(caller);
        LocalDate today = LocalDate.now();
        List<SchoolClass> mine = classes.findBySchoolIdAndTeacherUserIdOrderByNameAscSectionAsc(schoolId, caller.getUserId());

        List<DashboardDtos.ClassLine> classLines = new ArrayList<>();
        long myStudents = 0;
        long pending = 0;
        for (SchoolClass c : mine) {
            DashboardDtos.ClassLine line = classLine(schoolId, c, today);
            myStudents += line.studentCount();
            if (!line.attendanceMarkedToday()) {
                pending++;
            }
            classLines.add(line);
        }

        List<DashboardDtos.Tile> tiles = List.of(
                new DashboardDtos.Tile("My classes", String.valueOf(mine.size()), "assigned to you"),
                new DashboardDtos.Tile("My students", String.valueOf(myStudents), "in those classes"),
                new DashboardDtos.Tile("Attendance to mark", String.valueOf(pending), "still open today"));

        return new DashboardDtos.Dashboard(Role.TEACHER.name(), schoolName(schoolId), tiles,
                classLines, List.of(), List.of(), Map.of());
    }

    private DashboardDtos.Dashboard parent(AppPrincipal caller) {
        Long schoolId = guard.schoolOf(caller);
        LocalDate today = LocalDate.now();
        LocalDate monthAgo = today.minusDays(30);

        List<DashboardDtos.ChildLine> children = new ArrayList<>();
        BigDecimal totalDue = BigDecimal.ZERO;
        int worstAttendance = 100;
        boolean anyAttendanceMarked = false;

        for (Long studentId : guard.childrenOf(caller)) {
            Student student = students.findByIdAndSchoolId(studentId, schoolId).orElse(null);
            if (student == null) {
                continue;
            }
            long marked = attendance.countMarked(schoolId, studentId, monthAgo, today);
            long present = attendance.countPresent(schoolId, studentId, monthAgo, today);
            int percent = marked == 0 ? 0 : (int) Math.round(present * 100.0 / marked);
            if (marked > 0) {
                anyAttendanceMarked = true;
                worstAttendance = Math.min(worstAttendance, percent);
            }

            BigDecimal due = BigDecimal.ZERO;
            for (Invoice invoice : invoices.findBySchoolIdAndStudentIdOrderByIssueDateDescIdDesc(schoolId, studentId)) {
                if (invoice.getStatus() != InvoiceStatus.CANCELLED) {
                    due = due.add(invoice.balance());
                }
            }
            totalDue = totalDue.add(due);

            String className = student.getClassId() == null ? null
                    : classes.findByIdAndSchoolId(student.getClassId(), schoolId)
                            .map(c -> (c.getName() + " " + c.getSection()).trim()).orElse(null);
            children.add(new DashboardDtos.ChildLine(student.getId(), student.getFullName(), className,
                    percent, due));
        }

        List<DashboardDtos.Tile> tiles = List.of(
                new DashboardDtos.Tile("Children", String.valueOf(children.size()), "linked to you"),
                // Showing a percentage before any register is marked would read as a perfect record.
                new DashboardDtos.Tile("Attendance",
                        anyAttendanceMarked ? worstAttendance + "%" : "No records yet",
                        anyAttendanceMarked ? "lowest, last 30 days" : "nothing marked in the last 30 days"),
                new DashboardDtos.Tile("Fees due", rupees(totalDue), "across your children"));

        return new DashboardDtos.Dashboard(Role.PARENT.name(), schoolName(schoolId), tiles,
                List.of(), children, List.of(), Map.of());
    }

    private DashboardDtos.ClassLine classLine(Long schoolId, SchoolClass c, LocalDate today) {
        long count = students.findBySchoolIdAndClassIdAndActiveTrueOrderByRollNoAscFullNameAsc(schoolId, c.getId()).size();
        boolean marked = !attendance.findBySchoolIdAndClassIdAndOnDate(schoolId, c.getId(), today).isEmpty();
        return new DashboardDtos.ClassLine(c.getId(), (c.getName() + " " + c.getSection()).trim(), count, marked);
    }

    private String schoolName(Long schoolId) {
        return schools.findById(schoolId).map(School::getName).orElse("");
    }

    private BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** Money as a school in India would write it: ₹1,23,456.00 rather than 123456.00. */
    private String rupees(BigDecimal amount) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.of("en", "IN"));
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return "₹" + format.format(orZero(amount));
    }
}
