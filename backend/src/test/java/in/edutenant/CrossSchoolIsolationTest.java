package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** The wall between two schools on the same platform. Nothing here should ever be allowed. */
class CrossSchoolIsolationTest extends ApiTestBase {

    private JsonNode getJson(String path, String token) throws Exception {
        String body = mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    @DisplayName("A school admin's student list holds only their own school's children")
    void studentListIsOneSchoolOnly() throws Exception {
        JsonNode sunrise = getJson("/api/students", sunriseAdmin);
        JsonNode greenwood = getJson("/api/students", greenwoodAdmin);

        Assertions.assertTrue(sunrise.size() >= 3, "Sunrise should have its demo children");
        Assertions.assertEquals(1, greenwood.size(), "Greenwood has one demo child");

        for (JsonNode s : sunrise) {
            Assertions.assertNotEquals("Kabir Singh", s.get("fullName").asText(),
                    "Greenwood's child must not appear in Sunrise's list");
        }
        for (JsonNode s : greenwood) {
            Assertions.assertEquals("Kabir Singh", s.get("fullName").asText());
        }
    }

    @Test
    @DisplayName("One school's admin cannot open another school's student by id")
    void cannotReadAnotherSchoolsStudent() throws Exception {
        long kabirId = getJson("/api/students", greenwoodAdmin).get(0).get("id").asLong();

        mvc.perform(get("/api/students/" + kabirId).header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("One school's admin cannot open another school's class register")
    void cannotOpenAnotherSchoolsAttendance() throws Exception {
        long greenwoodClassId = getJson("/api/classes", greenwoodAdmin).get(0).get("id").asLong();

        mvc.perform(get("/api/attendance/sheet?classId=" + greenwoodClassId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("One school's admin cannot open another school's bill")
    void cannotReadAnotherSchoolsInvoice() throws Exception {
        JsonNode sunriseInvoices = getJson("/api/invoices", sunriseAdmin);
        Assertions.assertTrue(sunriseInvoices.size() > 0, "the demo data has a bill");
        long invoiceId = sunriseInvoices.get(0).get("id").asLong();

        mvc.perform(get("/api/invoices/" + invoiceId).header(HttpHeaders.AUTHORIZATION, bearer(greenwoodAdmin)))
                .andExpect(status().is4xxClientError());

        // And it must not show up in the other school's own list either.
        for (JsonNode i : getJson("/api/invoices", greenwoodAdmin)) {
            Assertions.assertNotEquals(invoiceId, i.get("id").asLong());
        }
    }

    @Test
    @DisplayName("A bill cannot be raised against another school's child")
    void cannotBillAnotherSchoolsStudent() throws Exception {
        long kabirId = getJson("/api/students", greenwoodAdmin).get(0).get("id").asLong();
        String body = """
                {"studentId":%d,"title":"Not allowed","items":[{"description":"Fee","amount":100}]}"""
                .formatted(kabirId);

        mvc.perform(post("/api/invoices").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Another school's teacher cannot be put in charge of a class")
    void cannotBorrowAnotherSchoolsTeacher() throws Exception {
        long sunriseTeacherId = -1;
        for (JsonNode u : getJson("/api/users?role=TEACHER", sunriseAdmin)) {
            sunriseTeacherId = u.get("id").asLong();
            break;
        }
        Assertions.assertTrue(sunriseTeacherId > 0);

        String body = """
                {"name":"Class 9","section":"A","teacherUserId":%d}""".formatted(sunriseTeacherId);
        mvc.perform(post("/api/classes").header(HttpHeaders.AUTHORIZATION, bearer(greenwoodAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A school's notices stay inside that school")
    void noticesStayInTheirSchool() throws Exception {
        JsonNode sunriseNotices = getJson("/api/notices", sunriseAdmin);
        JsonNode greenwoodNotices = getJson("/api/notices", greenwoodAdmin);
        Assertions.assertTrue(sunriseNotices.size() >= 2);

        for (JsonNode mine : sunriseNotices) {
            for (JsonNode theirs : greenwoodNotices) {
                Assertions.assertNotEquals(mine.get("id").asLong(), theirs.get("id").asLong());
            }
        }
    }

    @Test
    @DisplayName("A school admin cannot reach the platform owner's school list")
    void schoolAdminCannotListSchools() throws Exception {
        mvc.perform(get("/api/schools").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("The platform owner sees both schools")
    void ownerSeesBothSchools() throws Exception {
        mvc.perform(get("/api/schools").header(HttpHeaders.AUTHORIZATION, bearer(platformOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }
}
