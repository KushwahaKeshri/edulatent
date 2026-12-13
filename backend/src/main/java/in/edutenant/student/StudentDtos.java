package in.edutenant.student;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public class StudentDtos {

    public record StudentView(Long id, String admissionNo, String fullName, String rollNo, String gender,
                              LocalDate dateOfBirth, String guardianName, String guardianPhone,
                              Long classId, String className, boolean active, List<String> parentEmails) {
    }

    public record SaveStudentRequest(
            @NotBlank @Size(max = 200) String fullName,
            @Size(max = 60) String admissionNo,
            @Size(max = 20) String rollNo,
            @Size(max = 20) String gender,
            LocalDate dateOfBirth,
            @Size(max = 200) String guardianName,
            @Size(max = 40) String guardianPhone,
            Long classId) {
    }

    /** One row of a CSV import, plus whether it worked. */
    public record ImportRow(int line, String fullName, boolean imported, String message) {
    }

    public record ImportResult(int totalRows, int imported, int skipped, List<ImportRow> rows) {
    }

    public record LinkParentRequest(Long parentUserId, Long studentId) {
    }
}
