package in.edutenant.notice;

import in.edutenant.academic.SchoolClass;
import in.edutenant.academic.SchoolClassRepository;
import in.edutenant.common.ApiException;
import in.edutenant.common.NoticeAudience;
import in.edutenant.common.Role;
import in.edutenant.security.AppPrincipal;
import in.edutenant.student.Student;
import in.edutenant.student.StudentRepository;
import in.edutenant.tenant.AccessGuard;
import in.edutenant.user.AppUser;
import in.edutenant.user.AppUserRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoticeService {

    private final NoticeRepository notices;
    private final SchoolClassRepository classes;
    private final StudentRepository students;
    private final AppUserRepository users;
    private final AccessGuard guard;

    public NoticeService(NoticeRepository notices, SchoolClassRepository classes, StudentRepository students,
                         AppUserRepository users, AccessGuard guard) {
        this.notices = notices;
        this.classes = classes;
        this.students = students;
        this.users = users;
        this.guard = guard;
    }

    /**
     * What the caller is meant to read: whole-school notices, plus the class notices for the classes
     * they teach or their children sit in. An admin sees everything in the school.
     */
    @Transactional(readOnly = true)
    public List<NoticeDtos.NoticeView> list(AppPrincipal caller) {
        Long schoolId = guard.schoolOf(caller);
        if (caller.getRole() == Role.SCHOOL_ADMIN || caller.getRole() == Role.SUPER_ADMIN) {
            return notices.findBySchoolIdOrderByCreatedAtDesc(schoolId).stream()
                    .map(n -> toView(schoolId, n)).toList();
        }

        Set<Long> myClassIds = new LinkedHashSet<>();
        if (caller.getRole() == Role.TEACHER) {
            classes.findBySchoolIdAndTeacherUserIdOrderByNameAscSectionAsc(schoolId, caller.getUserId())
                    .forEach(c -> myClassIds.add(c.getId()));
        } else if (caller.getRole() == Role.PARENT) {
            for (Long childId : guard.childrenOf(caller)) {
                students.findByIdAndSchoolId(childId, schoolId)
                        .map(Student::getClassId)
                        .ifPresent(id -> {
                            if (id != null) {
                                myClassIds.add(id);
                            }
                        });
            }
        }

        Map<Long, Notice> visible = new LinkedHashMap<>();
        for (Long classId : myClassIds) {
            notices.findForClass(schoolId, classId).forEach(n -> visible.put(n.getId(), n));
        }
        // Whole-school notices reach everyone, even a parent whose child has no class yet.
        notices.findForClass(schoolId, null).forEach(n -> visible.put(n.getId(), n));

        List<Notice> sorted = new ArrayList<>(visible.values());
        sorted.sort(Comparator.comparing(Notice::getCreatedAt).reversed());
        return sorted.stream().map(n -> toView(schoolId, n)).toList();
    }

    @Transactional
    public NoticeDtos.NoticeView create(AppPrincipal caller, NoticeDtos.CreateNoticeRequest request) {
        Long schoolId = guard.schoolOf(caller);
        if (caller.getRole() == Role.PARENT) {
            throw ApiException.forbidden("Only school staff can post a notice");
        }

        Notice notice = new Notice();
        notice.setSchoolId(schoolId);
        notice.setTitle(request.title().trim());
        notice.setBody(request.body().trim());
        notice.setCreatedByUserId(caller.getUserId());

        if (request.classId() == null) {
            if (caller.getRole() == Role.TEACHER) {
                throw ApiException.forbidden("A teacher can post to their own class, not to the whole school");
            }
            notice.setAudience(NoticeAudience.WHOLE_SCHOOL);
            notice.setClassId(null);
        } else {
            // requireClass refuses a teacher who is not the class teacher of this class.
            SchoolClass sc = guard.requireClass(caller, request.classId());
            notice.setAudience(NoticeAudience.CLASS);
            notice.setClassId(sc.getId());
        }
        return toView(schoolId, notices.save(notice));
    }

    @Transactional
    public void delete(AppPrincipal caller, Long id) {
        Long schoolId = guard.schoolOf(caller);
        Notice notice = notices.findByIdAndSchoolId(id, schoolId)
                .orElseThrow(() -> ApiException.notFound("Notice"));
        boolean isAdmin = caller.getRole() == Role.SCHOOL_ADMIN;
        boolean isAuthor = caller.getUserId().equals(notice.getCreatedByUserId());
        if (!isAdmin && !isAuthor) {
            throw ApiException.forbidden("You can only take down a notice you posted");
        }
        notices.delete(notice);
    }

    private NoticeDtos.NoticeView toView(Long schoolId, Notice n) {
        String className = n.getClassId() == null ? null
                : classes.findByIdAndSchoolId(n.getClassId(), schoolId)
                        .map(c -> (c.getName() + " " + c.getSection()).trim()).orElse(null);
        String postedBy = n.getCreatedByUserId() == null ? null
                : users.findByIdAndSchoolId(n.getCreatedByUserId(), schoolId)
                        .map(AppUser::getFullName).orElse(null);
        return new NoticeDtos.NoticeView(n.getId(), n.getTitle(), n.getBody(), n.getAudience().name(),
                n.getClassId(), className, postedBy, n.getCreatedAt());
    }
}
