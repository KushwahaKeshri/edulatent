package in.edutenant.student;

import in.edutenant.security.AppPrincipal;
import in.edutenant.security.Caller;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<StudentDtos.StudentView> list(@Caller AppPrincipal caller,
                                              @RequestParam(required = false) Long classId) {
        return studentService.list(caller, classId);
    }

    @GetMapping("/{id}")
    public StudentDtos.StudentView get(@Caller AppPrincipal caller, @PathVariable Long id) {
        return studentService.get(caller, id);
    }

    @PostMapping
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public StudentDtos.StudentView create(@Caller AppPrincipal caller,
                                          @Valid @RequestBody StudentDtos.SaveStudentRequest request) {
        return studentService.create(caller, request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public StudentDtos.StudentView update(@Caller AppPrincipal caller, @PathVariable Long id,
                                          @Valid @RequestBody StudentDtos.SaveStudentRequest request) {
        return studentService.update(caller, id, request);
    }

    @PostMapping("/{id}/active")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public Map<String, String> setActive(@Caller AppPrincipal caller, @PathVariable Long id,
                                         @RequestParam boolean value) {
        studentService.setActive(caller, id, value);
        return Map.of("status", value ? "student is on the roll" : "student removed from the roll");
    }

    @PostMapping(value = "/import", consumes = "multipart/form-data")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public StudentDtos.ImportResult importCsv(@Caller AppPrincipal caller,
                                              @RequestParam("file") MultipartFile file) {
        return studentService.importCsv(caller, file);
    }

    @PostMapping("/parent-links")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public Map<String, String> link(@Caller AppPrincipal caller,
                                    @RequestBody StudentDtos.LinkParentRequest request) {
        studentService.linkParent(caller, request);
        return Map.of("status", "parent linked");
    }

    @DeleteMapping("/parent-links")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public Map<String, String> unlink(@Caller AppPrincipal caller, @RequestParam Long parentUserId,
                                      @RequestParam Long studentId) {
        studentService.unlinkParent(caller, parentUserId, studentId);
        return Map.of("status", "parent unlinked");
    }
}
