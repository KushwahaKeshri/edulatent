package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Putting children on the roll — the paths a school office actually uses. */
class StudentRollTest extends ApiTestBase {

    /** Sends a JSON POST as the given user and checks the status code. */
    private JsonNode send(String path, String token, String body, int expect) throws Exception {
        String out = mvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expect))
                .andReturn().getResponse().getContentAsString();
        return out.isBlank() ? null : json.readTree(out);
    }

    @Test
    @DisplayName("A student can be added with nothing but a name")
    void nameOnlyIsEnough() throws Exception {
        JsonNode student = send("/api/students", sunriseAdmin, """
                {"fullName":"Only A Name"}""", 200);
        Assertions.assertEquals("Only A Name", student.get("fullName").asText());
        Assertions.assertTrue(student.path("admissionNo").isMissingNode() || student.path("admissionNo").isNull(),
                "no admission number was given");
        Assertions.assertTrue(student.path("classId").isMissingNode() || student.path("classId").isNull(),
                "no class was given");
    }

    @Test
    @DisplayName("Two students with no admission number can both be on the roll")
    void twoStudentsWithoutAdmissionNumbers() throws Exception {
        send("/api/students", sunriseAdmin, "{\"fullName\":\"First No Number\"}", 200);
        send("/api/students", sunriseAdmin, "{\"fullName\":\"Second No Number\"}", 200);

        String roll = mvc.perform(get("/api/students").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Assertions.assertTrue(roll.contains("First No Number") && roll.contains("Second No Number"));
    }

    @Test
    @DisplayName("A student added with a class shows that class back")
    void studentWithClass() throws Exception {
        String classes = mvc.perform(get("/api/classes").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode first = json.readTree(classes).get(0);

        JsonNode student = send("/api/students", sunriseAdmin, """
                {"fullName":"Placed In A Class","classId":%d,"rollNo":"42"}"""
                .formatted(first.get("id").asLong()), 200);
        Assertions.assertEquals(first.get("label").asText(), student.get("className").asText());
        Assertions.assertEquals("42", student.get("rollNo").asText());
    }

    @Test
    @DisplayName("A student's details can be changed afterwards")
    void studentCanBeEdited() throws Exception {
        JsonNode student = send("/api/students", sunriseAdmin, "{\"fullName\":\"Before Edit\"}", 200);
        long id = student.get("id").asLong();

        mvc.perform(put("/api/students/" + id).header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"After Edit","guardianPhone":"9000000000"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("After Edit"))
                .andExpect(jsonPath("$.guardianPhone").value("9000000000"));
    }

    @Test
    @DisplayName("Taking a student off the roll hides them from the list")
    void studentCanBeTakenOffTheRoll() throws Exception {
        JsonNode student = send("/api/students", sunriseAdmin, "{\"fullName\":\"Leaving Soon\"}", 200);
        long id = student.get("id").asLong();

        mvc.perform(post("/api/students/" + id + "/active?value=false")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isOk());

        String roll = mvc.perform(get("/api/students").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Assertions.assertFalse(roll.contains("Leaving Soon"), "they should drop off the active roll");
    }

    @Test
    @DisplayName("A teacher and a parent account can be created, and the parent is linked to a child")
    void createStaffAndParent() throws Exception {
        send("/api/users", sunriseAdmin, """
                {"fullName":"New Teacher","email":"new.teacher@sunrise.test","role":"TEACHER",
                 "password":"Teach@12345"}""", 200);

        JsonNode child = send("/api/students", sunriseAdmin, "{\"fullName\":\"Linked Child\"}", 200);
        JsonNode parent = send("/api/users", sunriseAdmin, """
                {"fullName":"New Parent","email":"new.parent@sunrise.test","role":"PARENT",
                 "password":"Parent@12345","studentIds":[%d]}"""
                .formatted(child.get("id").asLong()), 200);
        Assertions.assertEquals(1, parent.get("linkedStudentIds").size());

        // The new parent can sign in and sees exactly that one child.
        String parentToken = token("new.parent@sunrise.test", "Parent@12345");
        mvc.perform(get("/api/students").header(HttpHeaders.AUTHORIZATION, bearer(parentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fullName").value("Linked Child"));
    }

    @Test
    @DisplayName("The same email cannot be used twice")
    void emailMustBeUnique() throws Exception {
        send("/api/users", sunriseAdmin, """
                {"fullName":"Already Here","email":"admin@sunrise.test","role":"TEACHER",
                 "password":"Teach@12345"}""", 400);
    }

    @Test
    @DisplayName("A school cannot create a platform owner")
    void schoolCannotMakeAnOwner() throws Exception {
        send("/api/users", sunriseAdmin, """
                {"fullName":"Sneaky","email":"sneaky@sunrise.test","role":"SUPER_ADMIN",
                 "password":"Sneaky@12345"}""", 403);
    }
}
