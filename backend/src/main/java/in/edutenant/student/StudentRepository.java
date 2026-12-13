package in.edutenant.student;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Long> {

    List<Student> findBySchoolIdAndActiveTrueOrderByFullNameAsc(Long schoolId);

    List<Student> findBySchoolIdAndClassIdAndActiveTrueOrderByRollNoAscFullNameAsc(Long schoolId, Long classId);

    Optional<Student> findByIdAndSchoolId(Long id, Long schoolId);

    Optional<Student> findBySchoolIdAndAdmissionNo(Long schoolId, String admissionNo);

    List<Student> findByIdInAndSchoolId(List<Long> ids, Long schoolId);

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
