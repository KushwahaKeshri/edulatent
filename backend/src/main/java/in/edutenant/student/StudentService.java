package in.edutenant.student;

import in.edutenant.academic.SchoolClass;
import in.edutenant.academic.SchoolClassRepository;
import in.edutenant.common.ApiException;
import in.edutenant.common.Role;
import in.edutenant.security.AppPrincipal;
import in.edutenant.tenant.AccessGuard;
import in.edutenant.user.AppUser;
import in.edutenant.user.AppUserRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class StudentService {

    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final ParentLinkRepository parentLinks;
    private final AppUserRepository users;
    private final AccessGuard guard;

    public StudentService(StudentRepository students, SchoolClassRepository classes,
                          ParentLinkRepository parentLinks, AppUserRepository users, AccessGuard guard) {
        this.students = students;
        this.classes = classes;
        this.parentLinks = parentLinks;
        this.users = users;
        this.guard = guard;
    }

    /**
     * The student list the caller is allowed to see. An admin sees the whole school, a teacher only the
     * children in the classes they teach, a parent only their own children.
     */
    @Transactional(readOnly = true)
    public List<StudentDtos.StudentView> list(AppPrincipal caller, Long classId) {
        Long schoolId = guard.schoolOf(caller);
        List<Student> visible = new ArrayList<>();

        if (caller.getRole() == Role.PARENT) {
            for (Long studentId : guard.childrenOf(caller)) {
                students.findByIdAndSchoolId(studentId, schoolId).ifPresent(visible::add);
            }
        } else if (caller.getRole() == Role.TEACHER) {
            List<SchoolClass> mine = classes.findBySchoolIdAndTeacherUserIdOrderByNameAscSectionAsc(schoolId, caller.getUserId());
            for (SchoolClass c : mine) {
                if (classId == null || classId.equals(c.getId())) {
                    visible.addAll(students.findBySchoolIdAndClassIdAndActiveTrueOrderByRollNoAscFullNameAsc(schoolId, c.getId()));
                }
            }
        } else if (classId != null) {
            visible.addAll(students.findBySchoolIdAndClassIdAndActiveTrueOrderByRollNoAscFullNameAsc(schoolId, classId));
        } else {
            visible.addAll(students.findBySchoolIdAndActiveTrueOrderByFullNameAsc(schoolId));
        }

        if (classId != null) {
            visible.removeIf(s -> !classId.equals(s.getClassId()));
        }
        return visible.stream().map(s -> toView(schoolId, s)).toList();
    }

    @Transactional(readOnly = true)
    public StudentDtos.StudentView get(AppPrincipal caller, Long studentId) {
        Student student = guard.requireStudent(caller, studentId);
        return toView(student.getSchoolId(), student);
    }

    @Transactional
    public StudentDtos.StudentView create(AppPrincipal caller, StudentDtos.SaveStudentRequest request) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        Student student = new Student();
        student.setSchoolId(schoolId);
        apply(schoolId, student, request);
        return toView(schoolId, students.save(student));
    }

    @Transactional
    public StudentDtos.StudentView update(AppPrincipal caller, Long studentId, StudentDtos.SaveStudentRequest request) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        Student student = students.findByIdAndSchoolId(studentId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Student"));
        apply(schoolId, student, request);
        return toView(schoolId, students.save(student));
    }

    @Transactional
    public void setActive(AppPrincipal caller, Long studentId, boolean active) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        Student student = students.findByIdAndSchoolId(studentId, schoolId)
                .orElseThrow(() -> ApiException.notFound("Student"));
        student.setActive(active);
        students.save(student);
    }

    /** Links a parent account to a child. Both must belong to the caller's school. */
    @Transactional
    public void linkParent(AppPrincipal caller, StudentDtos.LinkParentRequest request) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        AppUser parent = users.findByIdAndSchoolId(request.parentUserId(), schoolId)
                .orElseThrow(() -> ApiException.notFound("Parent account"));
        if (parent.getRole() != Role.PARENT) {
            throw ApiException.badRequest(parent.getFullName() + " is not a parent account");
        }
        Student student = students.findByIdAndSchoolId(request.studentId(), schoolId)
                .orElseThrow(() -> ApiException.notFound("Student"));
        if (parentLinks.existsBySchoolIdAndParentUserIdAndStudentId(schoolId, parent.getId(), student.getId())) {
            return;
        }
        ParentLink link = new ParentLink();
        link.setSchoolId(schoolId);
        link.setParentUserId(parent.getId());
        link.setStudentId(student.getId());
        parentLinks.save(link);
    }

    @Transactional
    public void unlinkParent(AppPrincipal caller, Long parentUserId, Long studentId) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        parentLinks.findBySchoolIdAndParentUserId(schoolId, parentUserId).stream()
                .filter(l -> l.getStudentId().equals(studentId))
                .forEach(parentLinks::delete);
    }

    /**
     * Imports students from a CSV file with the columns:
     * full name, admission no, roll no, gender, date of birth (yyyy-mm-dd), guardian name, guardian phone, class.
     * A bad row is reported and skipped; the good rows still go in.
     */
    @Transactional
    public StudentDtos.ImportResult importCsv(AppPrincipal caller, MultipartFile file) {
        guard.requireSchoolStaff(caller);
        Long schoolId = guard.schoolOf(caller);
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Please choose a CSV file");
        }

        List<StudentDtos.ImportRow> rows = new ArrayList<>();
        int imported = 0;
        int total = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) {
                    continue;
                }
                String[] cells = splitCsvLine(line);
                String first = cells.length > 0 ? cells[0].trim() : "";
                if (lineNo == 1 && first.toLowerCase().replace(" ", "").startsWith("fullname")) {
                    continue; // header row
                }
                total++;
                if (first.isEmpty()) {
                    rows.add(new StudentDtos.ImportRow(lineNo, "", false, "No name in the first column"));
                    continue;
                }
                try {
                    Student student = new Student();
                    student.setSchoolId(schoolId);
                    student.setFullName(first);
                    student.setAdmissionNo(blankToNull(cell(cells, 1)));
                    student.setRollNo(blankToNull(cell(cells, 2)));
                    student.setGender(blankToNull(cell(cells, 3)));
                    String dob = cell(cells, 4);
                    if (dob != null && !dob.isBlank()) {
                        student.setDateOfBirth(LocalDate.parse(dob.trim()));
                    }
                    student.setGuardianName(blankToNull(cell(cells, 5)));
                    student.setGuardianPhone(blankToNull(cell(cells, 6)));
                    String className = cell(cells, 7);
                    if (className != null && !className.isBlank()) {
                        student.setClassId(findClassByLabel(schoolId, className.trim()));
                    }
                    if (student.getAdmissionNo() != null
                            && students.findBySchoolIdAndAdmissionNo(schoolId, student.getAdmissionNo()).isPresent()) {
                        rows.add(new StudentDtos.ImportRow(lineNo, first, false,
                                "Admission number " + student.getAdmissionNo() + " is already used"));
                        continue;
                    }
                    students.save(student);
                    imported++;
                    rows.add(new StudentDtos.ImportRow(lineNo, first, true, "Added"));
                } catch (ApiException ex) {
                    rows.add(new StudentDtos.ImportRow(lineNo, first, false, ex.getMessage()));
                } catch (Exception ex) {
                    rows.add(new StudentDtos.ImportRow(lineNo, first, false, "Could not read this row"));
                }
            }
        } catch (IOException ex) {
            throw ApiException.badRequest("The file could not be read");
        }
        return new StudentDtos.ImportResult(total, imported, total - imported, rows);
    }

    private Long findClassByLabel(Long schoolId, String label) {
        String wanted = label.replaceAll("\\s+", " ").trim();
        for (SchoolClass c : classes.findBySchoolIdOrderByNameAscSectionAsc(schoolId)) {
            String full = (c.getName() + " " + c.getSection()).trim();
            if (full.equalsIgnoreCase(wanted) || c.getName().equalsIgnoreCase(wanted)
                    || full.replace(" ", "").equalsIgnoreCase(wanted.replace(" ", ""))) {
                return c.getId();
            }
        }
        throw ApiException.badRequest("No class called " + label);
    }

    private void apply(Long schoolId, Student student, StudentDtos.SaveStudentRequest request) {
        student.setFullName(request.fullName().trim());
        String admissionNo = blankToNull(request.admissionNo());
        if (admissionNo != null) {
            students.findBySchoolIdAndAdmissionNo(schoolId, admissionNo).ifPresent(existing -> {
                if (!existing.getId().equals(student.getId())) {
                    throw ApiException.badRequest("Admission number " + admissionNo + " is already used");
                }
            });
        }
        student.setAdmissionNo(admissionNo);
        student.setRollNo(blankToNull(request.rollNo()));
        student.setGender(blankToNull(request.gender()));
        student.setDateOfBirth(request.dateOfBirth());
        student.setGuardianName(blankToNull(request.guardianName()));
        student.setGuardianPhone(blankToNull(request.guardianPhone()));
        if (request.classId() == null) {
            student.setClassId(null);
        } else {
            student.setClassId(classes.findByIdAndSchoolId(request.classId(), schoolId)
                    .orElseThrow(() -> ApiException.notFound("Class")).getId());
        }
    }

    private StudentDtos.StudentView toView(Long schoolId, Student s) {
        String className = s.getClassId() == null ? null
                : classes.findByIdAndSchoolId(s.getClassId(), schoolId)
                        .map(c -> (c.getName() + " " + c.getSection()).trim()).orElse(null);
        List<String> parents = new ArrayList<>();
        parentLinks.findBySchoolIdAndStudentId(schoolId, s.getId())
                .forEach(l -> users.findByIdAndSchoolId(l.getParentUserId(), schoolId)
                        .ifPresent(u -> parents.add(u.getEmail())));
        return new StudentDtos.StudentView(s.getId(), s.getAdmissionNo(), s.getFullName(), s.getRollNo(),
                s.getGender(), s.getDateOfBirth(), s.getGuardianName(), s.getGuardianPhone(),
                s.getClassId(), className, s.isActive(), parents);
    }

    private static String cell(String[] cells, int index) {
        return index < cells.length ? cells[index] : null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Splits one CSV line, honouring double quotes around a value that contains a comma. */
    private static String[] splitCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                out.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        out.add(current.toString());
        return out.toArray(new String[0]);
    }
}
