package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** A teacher reaches their own class and nothing else. */
class TeacherScopeTest extends ApiTestBase {

    private JsonNode getJson(String path, String token) throws Exception {
        String body = mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    @DisplayName("A teacher is offered only the classes they are in charge of")
    void teacherSeesOwnClassesOnly() throws Exception {
        JsonNode mine = getJson("/api/classes", sunriseTeacher);
        Assertions.assertEquals(1, mine.size());
        Assertions.assertEquals("Class 5 A", mine.get(0).get("label").asText());

        JsonNode none = getJson("/api/classes", sunriseOtherTeacher);
        Assertions.assertEquals(0, none.size(), "a teacher with no class is offered none");
    }

    @Test
    @DisplayName("A teacher cannot open a register for a class they do not teach")
    void cannotOpenAnotherTeachersRegister() throws Exception {
        long notMine = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();
        mvc.perform(get("/api/attendance/sheet?classId=" + notMine)
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseOtherTeacher)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A teacher cannot mark attendance for a class they do not teach")
    void cannotMarkAnotherTeachersClass() throws Exception {
        long notMine = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();
        long studentId = getJson("/api/students?classId=" + notMine, sunriseAdmin).get(0).get("id").asLong();

        String body = """
                {"classId":%d,"onDate":"%s","entries":[{"studentId":%d,"status":"PRESENT"}]}"""
                .formatted(notMine, LocalDate.now(), studentId);

        mvc.perform(post("/api/attendance/mark")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseOtherTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A teacher cannot mark a child who sits in a different class")
    void cannotMarkAChildFromAnotherClass() throws Exception {
        long myClass = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();

        long outsider = -1;
        for (JsonNode s : getJson("/api/students", sunriseAdmin)) {
            if (!s.hasNonNull("classId") || s.get("classId").asLong() != myClass) {
                outsider = s.get("id").asLong();
                break;
            }
        }
        Assertions.assertTrue(outsider > 0, "the demo data has a child in another class");

        String body = """
                {"classId":%d,"onDate":"%s","entries":[{"studentId":%d,"status":"PRESENT"}]}"""
                .formatted(myClass, LocalDate.now(), outsider);

        mvc.perform(post("/api/attendance/mark")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A teacher's student list is their own class only")
    void teacherStudentListIsOwnClass() throws Exception {
        long myClass = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();
        JsonNode mine = getJson("/api/students", sunriseTeacher);
        Assertions.assertTrue(mine.size() > 0);
        for (JsonNode s : mine) {
            Assertions.assertEquals(myClass, s.get("classId").asLong());
        }
        Assertions.assertEquals(0, getJson("/api/students", sunriseOtherTeacher).size());
    }

    @Test
    @DisplayName("Fee records are not part of a teacher's account")
    void teacherCannotSeeFees() throws Exception {
        mvc.perform(get("/api/invoices").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A teacher cannot add students or create classes")
    void teacherCannotChangeTheRoll() throws Exception {
        mvc.perform(post("/api/students").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"No\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/classes").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Class 9\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A teacher can post to their own class but not to the whole school")
    void teacherNoticeScope() throws Exception {
        long myClass = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();

        mvc.perform(post("/api/notices").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Class test on Friday\",\"body\":\"Chapters 1-3\",\"classId\":%d}"
                                .formatted(myClass)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/notices").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Whole school\",\"body\":\"Not allowed\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A teacher can open and mark their own register")
    void teacherCanMarkOwnClass() throws Exception {
        long myClass = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();
        JsonNode sheet = getJson("/api/attendance/sheet?classId=" + myClass, sunriseTeacher);
        Assertions.assertTrue(sheet.get("rows").size() > 0);

        long studentId = sheet.get("rows").get(0).get("studentId").asLong();
        String body = """
                {"classId":%d,"onDate":"%s","entries":[{"studentId":%d,"status":"PRESENT"}]}"""
                .formatted(myClass, LocalDate.now(), studentId);
        mvc.perform(post("/api/attendance/mark").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }
}
