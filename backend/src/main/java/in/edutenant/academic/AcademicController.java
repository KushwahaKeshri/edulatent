package in.edutenant.academic;

import in.edutenant.security.AppPrincipal;
import in.edutenant.security.Caller;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AcademicController {

    private final AcademicService academicService;

    public AcademicController(AcademicService academicService) {
        this.academicService = academicService;
    }

    @GetMapping("/academic-years")
    public List<AcademicDtos.YearView> years(@Caller AppPrincipal caller) {
        return academicService.listYears(caller);
    }

    @PostMapping("/academic-years")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public AcademicDtos.YearView createYear(@Caller AppPrincipal caller,
                                            @Valid @RequestBody AcademicDtos.CreateYearRequest request) {
        return academicService.createYear(caller, request);
    }

    @GetMapping("/classes")
    public List<AcademicDtos.ClassView> classes(@Caller AppPrincipal caller) {
        return academicService.listClasses(caller);
    }

    @PostMapping("/classes")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public AcademicDtos.ClassView createClass(@Caller AppPrincipal caller,
                                              @Valid @RequestBody AcademicDtos.CreateClassRequest request) {
        return academicService.createClass(caller, request);
    }

    @PostMapping("/classes/{id}/teacher")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    public AcademicDtos.ClassView assignTeacher(@Caller AppPrincipal caller, @PathVariable Long id,
                                                @RequestParam(required = false) Long teacherUserId) {
        return academicService.assignTeacher(caller, id, teacherUserId);
    }
}
