package in.edutenant.security;

import in.edutenant.common.ApiException;
import in.edutenant.common.Role;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The signed-in person, as every request sees them.
 * schoolId comes from the signed token, never from the request body or a query parameter,
 * so a caller cannot ask for another school's data by changing a value.
 */
public class AppPrincipal implements UserDetails {

    private final Long userId;
    private final Long schoolId;
    private final String email;
    private final String fullName;
    private final Role role;

    public AppPrincipal(Long userId, Long schoolId, String email, String fullName, Role role) {
        this.userId = userId;
        this.schoolId = schoolId;
        this.email = email;
        this.fullName = fullName;
        this.role = role;
    }

    public Long getUserId() { return userId; }
    public Long getSchoolIdOrNull() { return schoolId; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }

    /** The school this request may touch. Platform owners must say which school instead. */
    public Long requireSchoolId() {
        if (schoolId == null) {
            throw ApiException.badRequest("Choose a school first");
        }
        return schoolId;
    }

    public boolean isSuperAdmin() { return role == Role.SUPER_ADMIN; }
    public boolean isSchoolAdmin() { return role == Role.SCHOOL_ADMIN; }
    public boolean isTeacher() { return role == Role.TEACHER; }
    public boolean isParent() { return role == Role.PARENT; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override public String getPassword() { return ""; }
    @Override public String getUsername() { return email; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
