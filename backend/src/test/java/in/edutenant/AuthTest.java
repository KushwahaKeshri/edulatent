package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class AuthTest extends ApiTestBase {

    @Test
    @DisplayName("A correct email and password returns a token and the signed-in user")
    void loginSucceeds() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@sunrise.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.user.role").value("SCHOOL_ADMIN"))
                .andExpect(jsonPath("$.user.schoolName").value("Sunrise Public School"));
    }

    @Test
    @DisplayName("A wrong password is refused")
    void wrongPasswordRefused() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@sunrise.test\",\"password\":\"not-the-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("An unknown email gets the same message as a wrong password, so no one can fish for accounts")
    void unknownEmailLooksTheSame() throws Exception {
        String unknown = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@nowhere.test\",\"password\":\"whatever12\"}"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String wrongPassword = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@sunrise.test\",\"password\":\"whatever12\"}"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        String a = json.readTree(unknown).get("error").asText();
        String b = json.readTree(wrongPassword).get("error").asText();
        org.junit.jupiter.api.Assertions.assertEquals(a, b);
    }

    @Test
    @DisplayName("No token means no data")
    void noTokenRefused() throws Exception {
        mvc.perform(get("/api/students")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A made-up token is refused")
    void forgedTokenRefused() throws Exception {
        mvc.perform(get("/api/students").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.real.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("The health check needs no sign-in")
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    @DisplayName("/me reports the school the token was issued for")
    void meReportsSchool() throws Exception {
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(greenwoodAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schoolName").value("Greenwood Academy"));
    }
}
