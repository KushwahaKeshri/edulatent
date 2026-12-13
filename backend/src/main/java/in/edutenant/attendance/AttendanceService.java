package in.edutenant.attendance;

import in.edutenant.academic.SchoolClass;
import in.edutenant.common.ApiException;
import in.edutenant.common.AttendanceStatus;
import in.edutenant.security.AppPrincipal;
import in.edutenant.student.Student;
import in.edutenant.student.StudentRepository;
import in.edutenant.tenant.AccessGuard;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceService {

    private final AttendanceRepository attendance;
    private final StudentRepository students;
    private final AccessGuard guard;

    public AttendanceService(AttendanceRepository attendance, StudentRepository students, AccessGuard guard) {
        this.attendance = attendance;
        this.students = students;
        this.guard = guard;
    }

    /** The register for one class on one day. A teacher can only open a class they teach. */
    @Transactional(readOnly = true)
    public AttendanceDtos.Sheet sheet(AppPrincipal caller, Long classId, LocalDate onDate) {
        SchoolClass sc = guard.requireClass(caller, classId);
        Long schoolId = sc.getSchoolId();
        LocalDate day = onDate == null ? LocalDate.now() : onDate;

        Map<Long, AttendanceRecord> marked = new HashMap<>();
        attendance.findBySchoolIdAndClassIdAndOnDate(schoolId, classId, day)
                .forEach(r -> marked.put(r.getStudentId(), r));

        List<AttendanceDtos.SheetRow> rows = new ArrayList<>();
        for (Student s : students.findBySchoolIdAndClassIdAndActiveTrueOrderByRollNoAscFullNameAsc(schoolId, classId)) {
            AttendanceRecord r = marked.get(s.getId());
            rows.add(new AttendanceDtos.SheetRow(s.getId(), s.getFullName(), s.getRollNo(),
                    r == null ? null : r.getStatus().name(), r == null ? null : r.getRemark()));
        }
        String className = (sc.getName() + " " + sc.getSection()).trim();
        return new AttendanceDtos.Sheet(classId, className, day, !marked.isEmpty(), rows);
    }

    /** Saves the register. Running it again for the same day updates what was already marked. */
    @Transactional
    public AttendanceDtos.Sheet mark(AppPrincipal caller, AttendanceDtos.MarkRequest request) {
        SchoolClass sc = guard.requireClass(caller, request.classId());
        Long schoolId = sc.getSchoolId();
        LocalDate day = request.onDate();
        if (day.isAfter(LocalDate.now())) {
            throw ApiException.badRequest("Attendance cannot be marked for a day in the future");
        }

        for (AttendanceDtos.MarkEntry entry : request.entries()) {
            // Each child is checked against this class, so one teacher cannot mark another class's child.
            Student student = students.findByIdAndSchoolId(entry.studentId(), schoolId)
                    .orElseThrow(() -> ApiException.notFound("Student " + entry.studentId()));
            if (!request.classId().equals(student.getClassId())) {
                throw ApiException.forbidden(student.getFullName() + " is not in this class");
            }
            AttendanceStatus status = parseStatus(entry.status());
            AttendanceRecord record = attendance
                    .findBySchoolIdAndStudentIdAndOnDate(schoolId, student.getId(), day)
                    .orElseGet(AttendanceRecord::new);
            record.setSchoolId(schoolId);
            record.setClassId(request.classId());
            record.setStudentId(student.getId());
            record.setOnDate(day);
            record.setStatus(status);
            record.setRemark(entry.remark());
            record.setMarkedByUserId(caller.getUserId());
            attendance.save(record);
        }
        return sheet(caller, request.classId(), day);
    }

    /** One child's attendance over a date range. A parent may only ask about their own child. */
    @Transactional(readOnly = true)
    public AttendanceDtos.StudentHistory history(AppPrincipal caller, Long studentId, LocalDate from, LocalDate to) {
        Student student = guard.requireStudent(caller, studentId);
        Long schoolId = student.getSchoolId();
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(30) : from;
        if (start.isAfter(end)) {
            throw ApiException.badRequest("The start date cannot be after the end date");
        }

        List<AttendanceDtos.HistoryDay> days = attendance
                .findBySchoolIdAndStudentIdAndOnDateBetweenOrderByOnDateDesc(schoolId, studentId, start, end).stream()
                .map(r -> new AttendanceDtos.HistoryDay(r.getOnDate(), r.getStatus().name(), r.getRemark()))
                .toList();
        long marked = attendance.countMarked(schoolId, studentId, start, end);
        long present = attendance.countPresent(schoolId, studentId, start, end);
        int percent = marked == 0 ? 0 : (int) Math.round(present * 100.0 / marked);
        return new AttendanceDtos.StudentHistory(studentId, student.getFullName(), start, end,
                marked, present, percent, days);
    }

    private AttendanceStatus parseStatus(String status) {
        try {
            return AttendanceStatus.valueOf(status.trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("Unknown attendance status: " + status);
        }
    }
}
