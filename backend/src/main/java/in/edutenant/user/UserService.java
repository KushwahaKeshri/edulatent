package in.edutenant.user;

import in.edutenant.common.ApiException;
import in.edutenant.common.Role;
import in.edutenant.security.AppPrincipal;
import in.edutenant.student.ParentLink;
import in.edutenant.student.ParentLinkRepository;
import in.edutenant.student.Student;
import in.edutenant.student.StudentRepository;
import in.edutenant.tenant.AccessGuard;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final AppUserRepository users;
    private final StudentRepository students;
    private final ParentLinkRepository parentLinks;
    private final PasswordEncoder encoder;
    private final AccessGuard guard;

    public UserService(AppUserRepository users, StudentRepository students, ParentLinkRepository parentLinks,
                       PasswordEncoder encoder, AccessGuard guard) {
        this.users = users;
        this.students = students;
        this.parentLinks = parentLinks;
        this.encoder = encoder;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public List<UserDtos.UserView> list(AppPrincipal caller, String role) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        List<AppUser> found = (role == null || role.isBlank())
                ? users.findBySchoolIdOrderByFullNameAsc(schoolId)
                : users.findBySchoolIdAndRoleOrderByFullNameAsc(schoolId, parseRole(role));
        return found.stream().map(u -> toView(schoolId, u)).toList();
    }

    @Transactional
    public UserDtos.UserView create(AppPrincipal caller, UserDtos.CreateUserRequest request) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        Role role = parseRole(request.role());
        if (role == Role.SUPER_ADMIN) {
            throw ApiException.forbidden("A platform owner cannot be created from a school");
        }
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.badRequest("That email is already in use");
        }

        AppUser user = new AppUser();
        user.setSchoolId(schoolId);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        user.setPasswordHash(encoder.encode(request.password()));
        user.setRole(role);
        AppUser saved = users.save(user);

        if (role == Role.PARENT && request.studentIds() != null) {
            for (Long studentId : request.studentIds()) {
                // Checked against this school, so a parent can never be linked to another school's child.
                Student student = students.findByIdAndSchoolId(studentId, schoolId)
                        .orElseThrow(() -> ApiException.notFound("Student " + studentId));
                ParentLink link = new ParentLink();
                link.setSchoolId(schoolId);
                link.setParentUserId(saved.getId());
                link.setStudentId(student.getId());
                parentLinks.save(link);
            }
        }
        return toView(schoolId, saved);
    }

    @Transactional
    public void resetPassword(AppPrincipal caller, Long userId, UserDtos.ResetPasswordRequest request) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        AppUser user = users.findByIdAndSchoolId(userId, schoolId)
                .orElseThrow(() -> ApiException.notFound("User"));
        user.setPasswordHash(encoder.encode(request.newPassword()));
        users.save(user);
    }

    @Transactional
    public void setActive(AppPrincipal caller, Long userId, boolean active) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        AppUser user = users.findByIdAndSchoolId(userId, schoolId)
                .orElseThrow(() -> ApiException.notFound("User"));
        if (user.getId().equals(caller.getUserId())) {
            throw ApiException.badRequest("You cannot switch off your own account");
        }
        user.setActive(active);
        users.save(user);
    }

    private UserDtos.UserView toView(Long schoolId, AppUser u) {
        List<Long> children = new ArrayList<>();
        if (u.getRole() == Role.PARENT) {
            parentLinks.findBySchoolIdAndParentUserId(schoolId, u.getId())
                    .forEach(l -> children.add(l.getStudentId()));
        }
        return new UserDtos.UserView(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(),
                u.getRole().name(), u.isActive(), children);
    }

    private Role parseRole(String role) {
        try {
            return Role.valueOf(role.trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("Unknown role: " + role);
        }
    }
}
