package com.tongtheanh.simplebank.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.support.IntegrationTest;
import org.junit.jupiter.api.Test;

class OpenApiTests extends IntegrationTest {

    @Test
    void docsArePublicAndListTheApi() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/transfers'].post").exists())
                .andExpect(jsonPath("$.paths['/accounts/me'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.RegisterRequest.properties.length()").value(4))
                .andExpect(jsonPath("$.components.schemas.RegisterRequest.properties.password.minLength").value(8))
                .andExpect(jsonPath("$.components.schemas.ChangePasswordRequest.properties.length()").value(2))
                .andExpect(jsonPath("$.paths['/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/auth/change-password'].post.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void swaggerUiIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
