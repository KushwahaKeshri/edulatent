package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

class AttendanceAndImportTest extends ApiTestBase {

    private JsonNode getJson(String path, String token) throws Exception {
        return json.readTree(mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Marking a register twice updates it instead of double counting")
    void markingIsRepeatable() throws Exception {
        long classId = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();
        JsonNode sheet = getJson("/api/attendance/sheet?classId=" + classId, sunriseTeacher);
        long studentId = sheet.get("rows").get(0).get("studentId").asLong();
        LocalDate day = LocalDate.now().minusDays(1);

        String body = """
                {"classId":%d,"onDate":"%s","entries":[{"studentId":%d,"status":"ABSENT","remark":"Unwell"}]}"""
                .formatted(classId, day, studentId);
        mvc.perform(post("/api/attendance/mark").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        String corrected = """
                {"classId":%d,"onDate":"%s","entries":[{"studentId":%d,"status":"PRESENT"}]}"""
                .formatted(classId, day, studentId);
        mvc.perform(post("/api/attendance/mark").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content(corrected))
                .andExpect(status().isOk());

        JsonNode history = getJson("/api/attendance/student/" + studentId
                + "?from=" + day + "&to=" + day, sunriseTeacher);
        Assertions.assertEquals(1, history.get("daysMarked").asLong(), "one day, not two");
        Assertions.assertEquals(1, history.get("daysPresent").asLong());
        Assertions.assertEquals(100, history.get("percentPresent").asInt());
    }

    @Test
    @DisplayName("Attendance cannot be marked for a day in the future")
    void noFutureAttendance() throws Exception {
        long classId = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();
        long studentId = getJson("/api/attendance/sheet?classId=" + classId, sunriseTeacher)
                .get("rows").get(0).get("studentId").asLong();

        String body = """
                {"classId":%d,"onDate":"%s","entries":[{"studentId":%d,"status":"PRESENT"}]}"""
                .formatted(classId, LocalDate.now().plusDays(3), studentId);
        mvc.perform(post("/api/attendance/mark").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("An unknown attendance status is refused")
    void unknownStatusRefused() throws Exception {
        long classId = getJson("/api/classes", sunriseTeacher).get(0).get("id").asLong();
        long studentId = getJson("/api/attendance/sheet?classId=" + classId, sunriseTeacher)
                .get("rows").get(0).get("studentId").asLong();

        String body = """
                {"classId":%d,"onDate":"%s","entries":[{"studentId":%d,"status":"MAYBE"}]}"""
                .formatted(classId, LocalDate.now(), studentId);
        mvc.perform(post("/api/attendance/mark").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A CSV import adds the good rows and reports the bad ones")
    void csvImport() throws Exception {
        String csv = """
                full name,admission no,roll no,gender,date of birth,guardian name,guardian phone,class
                Meera Joshi,ADM-2026-100,10,F,2015-04-12,Rohan Joshi,9000000001,Class 5 A
                "Vikram Rao, Jr",ADM-2026-101,11,M,2015-06-01,Sita Rao,9000000002,Class 5 A
                ,ADM-2026-102,12,M,2015-07-01,No Name,9000000003,Class 5 A
                Arjun Mehta,ADM-2026-103,13,M,not-a-date,Dev Mehta,9000000004,Class 5 A
                Nisha Kumar,ADM-2026-104,14,F,2015-08-09,Anil Kumar,9000000005,Class 99 Z
                """;
        MockMultipartFile file = new MockMultipartFile("file", "students.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        String out = mvc.perform(multipart("/api/students/import").file(file)
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode result = json.readTree(out);

        Assertions.assertEquals(5, result.get("totalRows").asInt());
        Assertions.assertEquals(2, result.get("imported").asInt(), "two clean rows");
        Assertions.assertEquals(3, result.get("skipped").asInt(), "no name, bad date, unknown class");

        // The quoted comma must stay inside the name.
        boolean foundQuoted = false;
        for (JsonNode s : getJson("/api/students", sunriseAdmin)) {
            if ("Vikram Rao, Jr".equals(s.get("fullName").asText())) {
                foundQuoted = true;
            }
        }
        Assertions.assertTrue(foundQuoted, "a name in quotes keeps its comma");
    }

    @Test
    @DisplayName("A duplicate admission number is refused")
    void duplicateAdmissionNumberRefused() throws Exception {
        String body = """
                {"fullName":"Copy Cat","admissionNo":"ADM-2026-001"}""";
        mvc.perform(post("/api/students").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A whole-school notice reaches a parent; another class's notice does not")
    void noticeReach() throws Exception {
        JsonNode parentNotices = getJson("/api/notices", aaravParent);
        boolean sawWholeSchool = false;
        for (JsonNode n : parentNotices) {
            if ("WHOLE_SCHOOL".equals(n.get("audience").asText())) {
                sawWholeSchool = true;
            }
            if ("CLASS".equals(n.get("audience").asText())) {
                Assertions.assertEquals("Class 5 A", n.get("className").asText(),
                        "a parent should only see their own child's class notices");
            }
        }
        Assertions.assertTrue(sawWholeSchool, "the demo data posts a school-wide notice");
    }

    @Test
    @DisplayName("Each role's dashboard answers with its own shape")
    void dashboardsPerRole() throws Exception {
        mvc.perform(get("/api/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(platformOwner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.schools.length()").value(2));
        mvc.perform(get("/api/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("SCHOOL_ADMIN"))
                .andExpect(jsonPath("$.schoolName").value("Sunrise Public School"));
        mvc.perform(get("/api/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(sunriseTeacher)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("TEACHER"))
                .andExpect(jsonPath("$.myClasses.length()").value(1));
        mvc.perform(get("/api/dashboard").header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("PARENT"))
                .andExpect(jsonPath("$.myChildren.length()").value(1));
    }
}
