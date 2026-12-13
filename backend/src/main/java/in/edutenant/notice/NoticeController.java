package in.edutenant.notice;

import in.edutenant.security.AppPrincipal;
import in.edutenant.security.Caller;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping
    public List<NoticeDtos.NoticeView> list(@Caller AppPrincipal caller) {
        return noticeService.list(caller);
    }

    @PostMapping
    public NoticeDtos.NoticeView create(@Caller AppPrincipal caller,
                                        @Valid @RequestBody NoticeDtos.CreateNoticeRequest request) {
        return noticeService.create(caller, request);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@Caller AppPrincipal caller, @PathVariable Long id) {
        noticeService.delete(caller, id);
        return Map.of("status", "notice taken down");
    }
}
