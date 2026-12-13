package in.edutenant.school;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Platform-owner screens: the list of schools on the platform. */
@RestController
@RequestMapping("/api/schools")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SchoolController {

    private final SchoolService schoolService;

    public SchoolController(SchoolService schoolService) {
        this.schoolService = schoolService;
    }

    @GetMapping
    public List<SchoolDtos.SchoolView> list() {
        return schoolService.list();
    }

    @PostMapping
    public SchoolDtos.SchoolView create(@Valid @RequestBody SchoolDtos.CreateSchoolRequest request) {
        return schoolService.create(request);
    }

    @GetMapping("/{id}")
    public SchoolDtos.SchoolView get(@PathVariable Long id) {
        return schoolService.get(id);
    }
}
