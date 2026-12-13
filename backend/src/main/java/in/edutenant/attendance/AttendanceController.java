package in.edutenant.attendance;

import in.edutenant.security.AppPrincipal;
import in.edutenant.security.Caller;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/sheet")
    public AttendanceDtos.Sheet sheet(@Caller AppPrincipal caller, @RequestParam Long classId,
                                      @RequestParam(required = false)
                                      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate onDate) {
        return attendanceService.sheet(caller, classId, onDate);
    }

    @PostMapping("/mark")
    @PreAuthorize("hasAnyRole('TEACHER','SCHOOL_ADMIN')")
    public AttendanceDtos.Sheet mark(@Caller AppPrincipal caller,
                                     @Valid @RequestBody AttendanceDtos.MarkRequest request) {
        return attendanceService.mark(caller, request);
    }

    @GetMapping("/student/{studentId}")
    public AttendanceDtos.StudentHistory history(@Caller AppPrincipal caller, @PathVariable Long studentId,
                                                 @RequestParam(required = false)
                                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                 @RequestParam(required = false)
                                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return attendanceService.history(caller, studentId, from, to);
    }
}
