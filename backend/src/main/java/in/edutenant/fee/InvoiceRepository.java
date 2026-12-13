package in.edutenant.fee;

import in.edutenant.common.InvoiceStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findBySchoolIdOrderByIssueDateDescIdDesc(Long schoolId);

    List<Invoice> findBySchoolIdAndStudentIdOrderByIssueDateDescIdDesc(Long schoolId, Long studentId);

    Optional<Invoice> findByIdAndSchoolId(Long id, Long schoolId);

    long countBySchoolId(Long schoolId);

    List<Invoice> findBySchoolIdAndStatusInOrderByDueDateAsc(Long schoolId, List<InvoiceStatus> statuses);

    @Query("select coalesce(sum(i.total - i.paidAmount), 0) from Invoice i "
            + "where i.schoolId = :schoolId and i.status <> in.edutenant.common.InvoiceStatus.CANCELLED")
    java.math.BigDecimal totalOutstanding(@Param("schoolId") Long schoolId);

    @Query("select coalesce(sum(i.paidAmount), 0) from Invoice i "
            + "where i.schoolId = :schoolId and i.status <> in.edutenant.common.InvoiceStatus.CANCELLED")
    java.math.BigDecimal totalCollected(@Param("schoolId") Long schoolId);
}
