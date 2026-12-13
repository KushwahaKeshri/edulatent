package in.edutenant.fee;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeHeadRepository extends JpaRepository<FeeHead, Long> {
    List<FeeHead> findBySchoolIdAndActiveTrueOrderByNameAsc(Long schoolId);
    Optional<FeeHead> findByIdAndSchoolId(Long id, Long schoolId);
}
