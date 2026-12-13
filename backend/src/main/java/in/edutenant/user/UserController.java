package in.edutenant.user;

import in.edutenant.security.AppPrincipal;
import in.edutenant.security.Caller;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Staff and parent accounts inside one school. School admins only. */
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('SCHOOL_ADMIN')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserDtos.UserView> list(@Caller AppPrincipal caller,
                                        @RequestParam(required = false) String role) {
        return userService.list(caller, role);
    }

    @PostMapping
    public UserDtos.UserView create(@Caller AppPrincipal caller,
                                    @Valid @RequestBody UserDtos.CreateUserRequest request) {
        return userService.create(caller, request);
    }

    @PostMapping("/{id}/password")
    public Map<String, String> resetPassword(@Caller AppPrincipal caller, @PathVariable Long id,
                                             @Valid @RequestBody UserDtos.ResetPasswordRequest request) {
        userService.resetPassword(caller, id, request);
        return Map.of("status", "password updated");
    }

    @PostMapping("/{id}/active")
    public Map<String, String> setActive(@Caller AppPrincipal caller, @PathVariable Long id,
                                         @RequestParam boolean value) {
        userService.setActive(caller, id, value);
        return Map.of("status", value ? "account switched on" : "account switched off");
    }
}
