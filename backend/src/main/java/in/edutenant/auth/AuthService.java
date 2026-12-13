package in.edutenant.auth;

import in.edutenant.common.ApiException;
import in.edutenant.school.SchoolRepository;
import in.edutenant.security.AppPrincipal;
import in.edutenant.security.JwtService;
import in.edutenant.user.AppUser;
import in.edutenant.user.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final SchoolRepository schools;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(AppUserRepository users, SchoolRepository schools,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.schools = schools;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        AppUser user = users.findByEmailIgnoreCase(request.email().trim())
                // Same message whether the email is unknown or the password is wrong,
                // so the page cannot be used to discover who has an account.
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect");
        }
        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account has been switched off");
        }

        String token = jwtService.createToken(user);
        return new AuthDtos.LoginResponse(token, jwtService.getAccessMinutes(), describe(user));
    }

    @Transactional(readOnly = true)
    public AuthDtos.MeResponse me(AppPrincipal principal) {
        AppUser user = users.findById(principal.getUserId())
                .orElseThrow(() -> ApiException.notFound("User"));
        return describe(user);
    }

    private AuthDtos.MeResponse describe(AppUser user) {
        String schoolName = user.getSchoolId() == null ? null
                : schools.findById(user.getSchoolId()).map(s -> s.getName()).orElse(null);
        return new AuthDtos.MeResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getRole().name(), user.getSchoolId(), schoolName);
    }
}
