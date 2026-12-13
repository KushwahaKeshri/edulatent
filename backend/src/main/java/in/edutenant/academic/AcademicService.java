package in.edutenant.academic;

import in.edutenant.common.ApiException;
import in.edutenant.common.Role;
import in.edutenant.security.AppPrincipal;
import in.edutenant.student.ParentLinkRepository;
import in.edutenant.student.Student;
import in.edutenant.student.StudentRepository;
import in.edutenant.tenant.AccessGuard;
import in.edutenant.user.AppUser;
import in.edutenant.user.AppUserRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AcademicService {

    private final AcademicYearRepository years;
    private final SchoolClassRepository classes;
    private final StudentRepository students;
    private final ParentLinkRepository parentLinks;
    private final AppUserRepository users;
    private final AccessGuard guard;

    public AcademicService(AcademicYearRepository years, SchoolClassRepository classes,
                           StudentRepository students, ParentLinkRepository parentLinks,
                           AppUserRepository users, AccessGuard guard) {
        this.years = years;
        this.classes = classes;
        this.students = students;
        this.parentLinks = parentLinks;
        this.users = users;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public List<AcademicDtos.YearView> listYears(AppPrincipal caller) {
        return years.findBySchoolIdOrderByStartDateDesc(guard.schoolOf(caller)).stream()
                .map(y -> new AcademicDtos.YearView(y.getId(), y.getName(), y.getStartDate(), y.getEndDate(), y.isCurrent()))
                .toList();
    }

    @Transactional
    public AcademicDtos.YearView createYear(AppPrincipal caller, AcademicDtos.CreateYearRequest request) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        if (request.endDate().isBefore(request.startDate())) {
            throw ApiException.badRequest("The end date cannot be before the start date");
        }
        AcademicYear year = new AcademicYear();
        year.setSchoolId(schoolId);
        year.setName(request.name().trim());
        year.setStartDate(request.startDate());
        year.setEndDate(request.endDate());
        if (request.current()) {
            years.findBySchoolIdAndCurrentTrue(schoolId).ifPresent(existing -> {
                existing.setCurrent(false);
                years.save(existing);
            });
            year.setCurrent(true);
        }
        AcademicYear saved = years.save(year);
        return new AcademicDtos.YearView(saved.getId(), saved.getName(), saved.getStartDate(),
                saved.getEndDate(), saved.isCurrent());
    }

    /**
     * Classes the caller is allowed to see: an admin sees every class in the school, a teacher only the
     * classes they are the class teacher of, a parent only the classes their own children sit in.
     */
    @Transactional(readOnly = true)
    public List<AcademicDtos.ClassView> listClasses(AppPrincipal caller) {
        Long schoolId = guard.schoolOf(caller);
        List<SchoolClass> visible;
        if (caller.getRole() == Role.TEACHER) {
            visible = classes.findBySchoolIdAndTeacherUserIdOrderByNameAscSectionAsc(schoolId, caller.getUserId());
        } else if (caller.getRole() == Role.PARENT) {
            Set<Long> classIds = new LinkedHashSet<>();
            for (Long studentId : guard.childrenOf(caller)) {
                students.findByIdAndSchoolId(studentId, schoolId)
                        .map(Student::getClassId)
                        .ifPresent(id -> {
                            if (id != null) {
                                classIds.add(id);
                            }
                        });
            }
            visible = new ArrayList<>();
            for (Long id : classIds) {
                classes.findByIdAndSchoolId(id, schoolId).ifPresent(visible::add);
            }
        } else {
            visible = classes.findBySchoolIdOrderByNameAscSectionAsc(schoolId);
        }
        return visible.stream().map(c -> toView(schoolId, c)).toList();
    }

    @Transactional
    public AcademicDtos.ClassView createClass(AppPrincipal caller, AcademicDtos.CreateClassRequest request) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        SchoolClass sc = new SchoolClass();
        sc.setSchoolId(schoolId);
        sc.setName(request.name().trim());
        sc.setSection(request.section() == null || request.section().isBlank() ? "A" : request.section().trim());
        sc.setAcademicYearId(resolveYear(schoolId, request.academicYearId()));
        sc.setTeacherUserId(checkTeacher(schoolId, request.teacherUserId()));
        return toView(schoolId, classes.save(sc));
    }

    @Transactional
    public AcademicDtos.ClassView assignTeacher(AppPrincipal caller, Long classId, Long teacherUserId) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        SchoolClass sc = classes.findByIdAndSchoolId(classId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Class"));
        sc.setTeacherUserId(checkTeacher(schoolId, teacherUserId));
        return toView(schoolId, classes.save(sc));
    }

    private Long resolveYear(Long schoolId, Long requested) {
        if (requested == null) {
            return years.findBySchoolIdAndCurrentTrue(schoolId).map(AcademicYear::getId).orElse(null);
        }
        return years.findByIdAndSchoolId(requested, schoolId)
                .orElseThrow(() -> ApiException.notFound("Academic year")).getId();
    }

    /** A class teacher must be a teacher of this same school. */
    private Long checkTeacher(Long schoolId, Long teacherUserId) {
        if (teacherUserId == null) {
            return null;
        }
        AppUser teacher = users.findByIdAndSchoolId(teacherUserId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Teacher"));
        if (teacher.getRole() != Role.TEACHER) {
            throw ApiException.badRequest(teacher.getFullName() + " is not a teacher");
        }
        return teacher.getId();
    }

    private AcademicDtos.ClassView toView(Long schoolId, SchoolClass c) {
        String teacherName = c.getTeacherUserId() == null ? null
                : users.findByIdAndSchoolId(c.getTeacherUserId(), schoolId).map(AppUser::getFullName).orElse(null);
        long count = students.findBySchoolIdAndClassIdAndActiveTrueOrderByRollNoAscFullNameAsc(schoolId, c.getId()).size();
        String label = c.getName() + " " + c.getSection();
        return new AcademicDtos.ClassView(c.getId(), c.getName(), c.getSection(), label.trim(),
                c.getAcademicYearId(), c.getTeacherUserId(), teacherName, count);
    }
}
