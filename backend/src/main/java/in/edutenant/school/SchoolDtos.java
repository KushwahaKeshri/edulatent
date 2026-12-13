package in.edutenant.school;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class SchoolDtos {

    public record SchoolView(Long id, String name, String code, String address, String phone,
                             boolean active, long studentCount) {
    }

    /** Creates a school and its first administrator in one step. */
    public record CreateSchoolRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 40) String code,
            String address,
            String phone,
            @NotBlank @Size(max = 200) String adminName,
            @NotBlank @Email String adminEmail,
            @NotBlank @Size(min = 8, message = "Password must be at least 8 characters") String adminPassword) {
    }
}
