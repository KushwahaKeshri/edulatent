package in.edutenant.notice;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    List<Notice> findBySchoolIdOrderByCreatedAtDesc(Long schoolId);

    Optional<Notice> findByIdAndSchoolId(Long id, Long schoolId);

    /** What one class should see: school-wide notices plus notices for that class. */
    @Query("select n from Notice n where n.schoolId = :schoolId and "
            + "(n.audience = in.edutenant.common.NoticeAudience.WHOLE_SCHOOL or n.classId = :classId) "
            + "order by n.createdAt desc")
    List<Notice> findForClass(@Param("schoolId") Long schoolId, @Param("classId") Long classId);
}
