package in.edutenant.notice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public class NoticeDtos {

    public record NoticeView(Long id, String title, String body, String audience, Long classId,
                             String className, String postedBy, Instant createdAt) {
    }

    public record CreateNoticeRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank String body,
            /** Leave the class empty to post to the whole school. */
            Long classId) {
    }
}
