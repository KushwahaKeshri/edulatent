package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

/** Shared plumbing: sign in as one of the demo accounts and keep the token for the request headers. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestBase {

    protected static final String PASSWORD = "Test@12345";

    @Autowired
    protected MockMvc mvc;

    /** Only used to pick values out of the JSON the API returns, so a plain mapper is enough. */
    protected final ObjectMapper json = new ObjectMapper();

    protected String sunriseAdmin;
    protected String sunriseTeacher;
    protected String sunriseOtherTeacher;
    protected String aaravParent;
    protected String diyaParent;
    protected String greenwoodAdmin;
    protected String platformOwner;

    @BeforeEach
    void signInEveryone() throws Exception {
        sunriseAdmin = token("admin@sunrise.test", PASSWORD);
        sunriseTeacher = token("teacher@sunrise.test", PASSWORD);
        sunriseOtherTeacher = token("teacher2@sunrise.test", PASSWORD);
        aaravParent = token("parent.aarav@sunrise.test", PASSWORD);
        diyaParent = token("parent.diya@sunrise.test", PASSWORD);
        greenwoodAdmin = token("admin@greenwood.test", PASSWORD);
        platformOwner = token("owner@edutenant.in", "Owner@12345");
    }

    protected String token(String email, String password) throws Exception {
        String body = """
                {"email":"%s","password":"%s"}""".formatted(email, password);
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        if (result.getResponse().getStatus() != 200) {
            throw new IllegalStateException("Could not sign in as " + email
                    + ": " + result.getResponse().getContentAsString());
        }
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }
}
