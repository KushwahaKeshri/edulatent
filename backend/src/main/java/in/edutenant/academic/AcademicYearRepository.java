package in.edutenant.academic;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long> {
    List<AcademicYear> findBySchoolIdOrderByStartDateDesc(Long schoolId);
    Optional<AcademicYear> findByIdAndSchoolId(Long id, Long schoolId);
    Optional<AcademicYear> findBySchoolIdAndCurrentTrue(Long schoolId);
}
