package in.edutenant.dashboard;

import in.edutenant.security.AppPrincipal;
import in.edutenant.security.Caller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The home screen for whoever is signed in. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public DashboardDtos.Dashboard dashboard(@Caller AppPrincipal caller) {
        return dashboardService.forCaller(caller);
    }
}
