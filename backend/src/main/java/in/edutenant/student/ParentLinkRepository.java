package in.edutenant.student;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParentLinkRepository extends JpaRepository<ParentLink, Long> {

    List<ParentLink> findBySchoolIdAndParentUserId(Long schoolId, Long parentUserId);

    List<ParentLink> findBySchoolIdAndStudentId(Long schoolId, Long studentId);

    /** The single check behind every parent request: is this child really theirs? */
    boolean existsBySchoolIdAndParentUserIdAndStudentId(Long schoolId, Long parentUserId, Long studentId);

    boolean existsByParentUserIdAndStudentId(Long parentUserId, Long studentId);
}
