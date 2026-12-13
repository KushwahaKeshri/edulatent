package in.edutenant.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public class UserDtos {

    public record UserView(Long id, String email, String fullName, String phone, String role,
                           boolean active, List<Long> linkedStudentIds) {
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 200) String fullName,
            @NotBlank @Email String email,
            String phone,
            @NotNull String role,
            @NotBlank @Size(min = 8, message = "Password must be at least 8 characters") String password,
            /** For a parent: the children to link straight away. */
            List<Long> studentIds) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(min = 8, message = "Password must be at least 8 characters") String newPassword) {
    }
}
