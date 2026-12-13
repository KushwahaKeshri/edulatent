package in.edutenant.school;

import in.edutenant.common.ApiException;
import in.edutenant.common.Role;
import in.edutenant.student.StudentRepository;
import in.edutenant.user.AppUser;
import in.edutenant.user.AppUserRepository;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SchoolService {

    private final SchoolRepository schools;
    private final AppUserRepository users;
    private final StudentRepository students;
    private final PasswordEncoder encoder;

    public SchoolService(SchoolRepository schools, AppUserRepository users,
                         StudentRepository students, PasswordEncoder encoder) {
        this.schools = schools;
        this.users = users;
        this.students = students;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<SchoolDtos.SchoolView> list() {
        return schools.findAllByOrderByNameAsc().stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public SchoolDtos.SchoolView get(Long id) {
        return toView(schools.findById(id).orElseThrow(() -> ApiException.notFound("School")));
    }

    @Transactional
    public SchoolDtos.SchoolView create(SchoolDtos.CreateSchoolRequest request) {
        String code = request.code().trim().toUpperCase();
        if (schools.existsByCode(code)) {
            throw ApiException.badRequest("A school with the code " + code + " already exists");
        }
        if (users.existsByEmailIgnoreCase(request.adminEmail().trim())) {
            throw ApiException.badRequest("That email is already in use");
        }

        School school = new School();
        school.setName(request.name().trim());
        school.setCode(code);
        school.setAddress(request.address());
        school.setPhone(request.phone());
        School saved = schools.save(school);

        AppUser admin = new AppUser();
        admin.setSchoolId(saved.getId());
        admin.setEmail(request.adminEmail().trim().toLowerCase());
        admin.setPasswordHash(encoder.encode(request.adminPassword()));
        admin.setFullName(request.adminName().trim());
        admin.setRole(Role.SCHOOL_ADMIN);
        users.save(admin);

        return toView(saved);
    }

    private SchoolDtos.SchoolView toView(School s) {
        return new SchoolDtos.SchoolView(s.getId(), s.getName(), s.getCode(), s.getAddress(),
                s.getPhone(), s.isActive(), students.countBySchoolIdAndActiveTrue(s.getId()));
    }
}
