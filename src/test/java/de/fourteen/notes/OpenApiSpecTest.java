package de.fourteen.notes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Writes the description of the API to build/openapi/openapi.json. The frontend types
 * (frontend/src/api.d.ts) are generated from it, and `./gradlew build` fails when the committed
 * file differs (.github/api-types.sh).
 */
@SpringBootTest(
        properties = {
            "spring.security.user.name=test",
            "spring.security.user.password=secret",
            "github.token=",
            "springdoc.swagger-ui.enabled=false"
        })
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, NullnessInApiDescription.class})
class OpenApiSpecTest {

    private static final Path SPEC = Path.of("build/openapi/openapi.json");

    @Autowired private MockMvc mvc;

    @Test
    void the_description_of_the_api_is_written_for_the_frontend_types() throws Exception {
        String login =
                "Basic "
                        + Base64.getEncoder()
                                .encodeToString("test:secret".getBytes(StandardCharsets.UTF_8));
        String json =
                mvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, login))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);

        assertThat(json).contains("\"/api/notes\"", "\"/api/ideas\"", "\"/api/preview\"");
        Files.createDirectories(SPEC.getParent());
        Files.writeString(SPEC, json);
    }
}
