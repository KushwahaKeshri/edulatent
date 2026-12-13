package in.edutenant.academic;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public class AcademicDtos {

    public record YearView(Long id, String name, LocalDate startDate, LocalDate endDate, boolean current) {
    }

    public record CreateYearRequest(
            @NotBlank @Size(max = 40) String name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            boolean current) {
    }

    public record ClassView(Long id, String name, String section, String label, Long academicYearId,
                            Long teacherUserId, String teacherName, long studentCount) {
    }

    public record CreateClassRequest(
            @NotBlank @Size(max = 40) String name,
            @Size(max = 20) String section,
            Long academicYearId,
            Long teacherUserId) {
    }
}
