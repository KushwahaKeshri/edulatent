package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** The wall between two families inside the same school. */
class FamilyPrivacyTest extends ApiTestBase {

    private JsonNode getJson(String path, String token) throws Exception {
        String body = mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private long otherChildId() throws Exception {
        for (JsonNode s : getJson("/api/students", diyaParent)) {
            return s.get("id").asLong();
        }
        throw new IllegalStateException("the demo data should link a second family");
    }

    @Test
    @DisplayName("A parent's student list holds only their own children")
    void parentSeesOnlyOwnChildren() throws Exception {
        JsonNode mine = getJson("/api/students", aaravParent);
        Assertions.assertEquals(1, mine.size());
        Assertions.assertEquals("Aarav Patel", mine.get(0).get("fullName").asText());
    }

    @Test
    @DisplayName("A parent cannot open another family's child by id")
    void cannotReadAnotherFamilysChild() throws Exception {
        mvc.perform(get("/api/students/" + otherChildId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A parent cannot read another family's attendance")
    void cannotReadAnotherFamilysAttendance() throws Exception {
        mvc.perform(get("/api/attendance/student/" + otherChildId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A parent cannot read another family's bills")
    void cannotReadAnotherFamilysInvoices() throws Exception {
        mvc.perform(get("/api/invoices?studentId=" + otherChildId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A parent's own bills are their own children's only")
    void parentInvoiceListIsOwnChildrenOnly() throws Exception {
        long other = otherChildId();
        for (JsonNode invoice : getJson("/api/invoices", aaravParent)) {
            Assertions.assertNotEquals(other, invoice.get("studentId").asLong());
        }
    }

    @Test
    @DisplayName("A parent cannot open a class register")
    void parentCannotOpenRegister() throws Exception {
        long classId = getJson("/api/classes", aaravParent).get(0).get("id").asLong();
        mvc.perform(get("/api/attendance/sheet?classId=" + classId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A parent cannot add a student, post a notice, or raise a bill")
    void parentCannotWriteSchoolData() throws Exception {
        mvc.perform(post("/api/students").header(HttpHeaders.AUTHORIZATION, bearer(aaravParent))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Not allowed\"}"))
                .andExpect(status().is4xxClientError());

        mvc.perform(post("/api/notices").header(HttpHeaders.AUTHORIZATION, bearer(aaravParent))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Not allowed\",\"body\":\"No\"}"))
                .andExpect(status().is4xxClientError());

        long myChild = getJson("/api/students", aaravParent).get(0).get("id").asLong();
        mvc.perform(post("/api/invoices").header(HttpHeaders.AUTHORIZATION, bearer(aaravParent))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":%d,\"items\":[{\"description\":\"x\",\"amount\":1}]}"
                                .formatted(myChild)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("A parent can read their own child's attendance and bills")
    void parentCanReadOwnChild() throws Exception {
        long myChild = getJson("/api/students", aaravParent).get(0).get("id").asLong();
        mvc.perform(get("/api/attendance/student/" + myChild)
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/invoices?studentId=" + myChild)
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().isOk());
    }
}
