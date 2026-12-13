package in.edutenant.tenant;

import in.edutenant.academic.SchoolClass;
import in.edutenant.academic.SchoolClassRepository;
import in.edutenant.common.ApiException;
import in.edutenant.security.AppPrincipal;
import in.edutenant.student.ParentLinkRepository;
import in.edutenant.student.Student;
import in.edutenant.student.StudentRepository;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Every rule about "may this person see this record" lives here, so the answer is
 * the same everywhere and can be tested in one place.
 *
 * The three walls:
 *   1. School    - a record is only reachable inside its own school.
 *   2. Class     - a teacher only reaches classes they are the class teacher of.
 *   3. Family    - a parent only reaches children linked to them.
 */
@Component
public class AccessGuard {

    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final ParentLinkRepository parentLinks;

    public AccessGuard(StudentRepository students, SchoolClassRepository classes, ParentLinkRepository parentLinks) {
        this.students = students;
        this.classes = classes;
        this.parentLinks = parentLinks;
    }

    /** The school the caller is working in. A platform owner may pass one in explicitly. */
    public Long schoolOf(AppPrincipal user) {
        return user.requireSchoolId();
    }

    /** A platform owner may act inside a named school; everyone else only inside their own. */
    public Long resolveSchool(AppPrincipal user, Long requestedSchoolId) {
        if (user.isSuperAdmin()) {
            if (requestedSchoolId == null) {
                throw ApiException.badRequest("schoolId is required");
            }
            return requestedSchoolId;
        }
        Long own = user.requireSchoolId();
        if (requestedSchoolId != null && !requestedSchoolId.equals(own)) {
            throw ApiException.forbidden("That school is not yours");
        }
        return own;
    }

    /** Loads a student, or refuses, applying all three walls. */
    public Student requireStudent(AppPrincipal user, Long studentId) {
        Long schoolId = schoolOf(user);
        Student student = students.findByIdAndSchoolId(studentId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Student"));

        if (user.isParent()) {
            boolean mine = parentLinks.existsBySchoolIdAndParentUserIdAndStudentId(
                    schoolId, user.getUserId(), studentId);
            if (!mine) {
                throw ApiException.forbidden("This is not your child's record");
            }
        } else if (user.isTeacher()) {
            if (student.getClassId() == null || !teachesClass(user, student.getClassId())) {
                throw ApiException.forbidden("This student is not in your class");
            }
        }
        return student;
    }

    /** Loads a class, or refuses. Teachers only get their own classes. */
    public SchoolClass requireClass(AppPrincipal user, Long classId) {
        Long schoolId = schoolOf(user);
        SchoolClass schoolClass = classes.findByIdAndSchoolId(classId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Class"));
        if (user.isTeacher() && !user.getUserId().equals(schoolClass.getTeacherUserId())) {
            throw ApiException.forbidden("You are not assigned to this class");
        }
        if (user.isParent()) {
            throw ApiException.forbidden("Parents cannot open a whole class");
        }
        return schoolClass;
    }

    public boolean teachesClass(AppPrincipal user, Long classId) {
        return classes.findByIdAndSchoolId(classId, schoolOf(user))
                .map(c -> user.getUserId().equals(c.getTeacherUserId()))
                .orElse(false);
    }

    /** The children a parent may see. Empty when nothing is linked yet. */
    public List<Long> childrenOf(AppPrincipal user) {
        return parentLinks.findBySchoolIdAndParentUserId(schoolOf(user), user.getUserId())
                .stream().map(l -> l.getStudentId()).toList();
    }

    /** Refuses anyone who is not staff of this school. */
    public void requireSchoolStaff(AppPrincipal user) {
        if (!(user.isSchoolAdmin() || user.isSuperAdmin())) {
            throw ApiException.forbidden("Only a school administrator can do this");
        }
    }
}
