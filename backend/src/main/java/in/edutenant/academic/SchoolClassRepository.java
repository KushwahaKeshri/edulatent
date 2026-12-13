package in.edutenant.academic;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {
    List<SchoolClass> findBySchoolIdOrderByNameAscSectionAsc(Long schoolId);
    Optional<SchoolClass> findByIdAndSchoolId(Long id, Long schoolId);
    /** The classes one teacher is responsible for. */
    List<SchoolClass> findBySchoolIdAndTeacherUserIdOrderByNameAscSectionAsc(Long schoolId, Long teacherUserId);
    long countBySchoolId(Long schoolId);
}
