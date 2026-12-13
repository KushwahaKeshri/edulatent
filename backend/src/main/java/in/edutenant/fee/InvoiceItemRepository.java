package in.edutenant.fee;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceItemRepository extends JpaRepository<InvoiceItem, Long> {
    List<InvoiceItem> findBySchoolIdAndInvoiceId(Long schoolId, Long invoiceId);
}
