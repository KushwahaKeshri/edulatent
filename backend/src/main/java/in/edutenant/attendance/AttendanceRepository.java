package in.edutenant.attendance;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRepository extends JpaRepository<AttendanceRecord, Long> {

    List<AttendanceRecord> findBySchoolIdAndClassIdAndOnDate(Long schoolId, Long classId, LocalDate onDate);

    Optional<AttendanceRecord> findBySchoolIdAndStudentIdAndOnDate(Long schoolId, Long studentId, LocalDate onDate);

    List<AttendanceRecord> findBySchoolIdAndStudentIdAndOnDateBetweenOrderByOnDateDesc(
            Long schoolId, Long studentId, LocalDate from, LocalDate to);

    long countBySchoolIdAndOnDateAndStatus(Long schoolId, LocalDate onDate, in.edutenant.common.AttendanceStatus status);

    @Query("select count(a) from AttendanceRecord a where a.schoolId = :schoolId and a.studentId = :studentId "
            + "and a.onDate between :from and :to and a.status = in.edutenant.common.AttendanceStatus.PRESENT")
    long countPresent(@Param("schoolId") Long schoolId, @Param("studentId") Long studentId,
                      @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select count(a) from AttendanceRecord a where a.schoolId = :schoolId and a.studentId = :studentId "
            + "and a.onDate between :from and :to")
    long countMarked(@Param("schoolId") Long schoolId, @Param("studentId") Long studentId,
                     @Param("from") LocalDate from, @Param("to") LocalDate to);
}
