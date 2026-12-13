package in.edutenant.common;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The screens are a single page that handles its own addresses (/students, /fees and so on).
 * When the browser asks the server for one of those directly — someone reloads the page, or
 * opens a link — the server hands back the same index.html and the page sorts itself out.
 * Anything under /api is left alone, so this never swallows a real API call.
 */
@Controller
public class SpaController {

    @GetMapping({"/", "/students", "/classes", "/attendance", "/fees", "/notices", "/people", "/schools"})
    public String screens() {
        return "forward:/index.html";
    }
}
