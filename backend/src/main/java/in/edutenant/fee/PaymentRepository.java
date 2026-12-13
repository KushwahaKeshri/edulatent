package in.edutenant.fee;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findBySchoolIdOrderByPaidOnDescIdDesc(Long schoolId);
    List<Payment> findBySchoolIdAndStudentIdOrderByPaidOnDescIdDesc(Long schoolId, Long studentId);
    List<Payment> findBySchoolIdAndInvoiceIdOrderByPaidOnAsc(Long schoolId, Long invoiceId);
    Optional<Payment> findByIdAndSchoolId(Long id, Long schoolId);
    long countBySchoolId(Long schoolId);
}
