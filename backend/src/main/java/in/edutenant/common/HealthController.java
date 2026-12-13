package in.edutenant.common;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A tiny public endpoint so a host — or a person waiting for the app to come up — can
 * check it is alive. It answers "starting" until first-run setup has finished, and
 * "ok" only once the app can really be signed in to.
 */
@RestController
public class HealthController {

    private final StartupState startup;

    public HealthController(StartupState startup) {
        this.startup = startup;
    }

    @GetMapping("/api/health")
    public ResponseEntity<Map<String, Object>> health() {
        boolean ready = startup.isReady();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", ready ? "ok" : "starting");
        body.put("time", Instant.now().toString());
        return ResponseEntity.status(ready ? 200 : 503).body(body);
    }
}
