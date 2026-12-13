package in.edutenant.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {
    }

    public record LoginResponse(
            String token,
            long expiresInMinutes,
            MeResponse user) {
    }

    public record MeResponse(
            Long userId,
            String email,
            String fullName,
            String role,
            Long schoolId,
            String schoolName) {
    }
}
