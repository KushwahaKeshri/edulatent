package in.edutenant.user;

import in.edutenant.common.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /** Scoped lookup: used everywhere so one school can never read another school's users. */
    Optional<AppUser> findByIdAndSchoolId(Long id, Long schoolId);

    List<AppUser> findBySchoolIdOrderByFullNameAsc(Long schoolId);

    List<AppUser> findBySchoolIdAndRoleOrderByFullNameAsc(Long schoolId, Role role);

    long countBySchoolIdAndRole(Long schoolId, Role role);
}
