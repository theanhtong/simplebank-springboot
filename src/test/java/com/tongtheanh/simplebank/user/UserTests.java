package com.tongtheanh.simplebank.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.auth.AuthService;
import com.tongtheanh.simplebank.auth.dto.ChangePasswordRequest;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import com.tongtheanh.simplebank.user.dto.UpdateProfileRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class UserTests extends IntegrationTest {

    @Autowired
    private UserService userService;
    @Autowired
    private AuthService authService;

    @Test
    void updatesOnlyTheName() throws Exception {
        Customer customer = newCustomer(0);
        String email = userService.getProfile(customer.userId()).email();

        update(customer, "{\"fullName\": \"New Name\", \"email\": \"other@example.com\"}")
                .andExpect(status().isOk());

        mvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(jsonPath("$.fullName").value("New Name"))
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void rejectsInvalidName() throws Exception {
        Customer customer = newCustomer(0);

        update(customer, "{}").andExpect(status().isBadRequest());
        update(customer, "{\"fullName\": \" \"}").andExpect(status().isBadRequest());
        update(customer, "{\"fullName\": \"" + "x".repeat(101) + "\"}").andExpect(status().isBadRequest());
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(put("/users/me").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\": \"Name\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void parallelProfileUpdateDoesNotRestoreTheOldPassword() throws Exception {
        for (int i = 0; i < 10; i++) {
            String username = "profile_race_" + i;
            Long userId = authService.register(
                    new RegisterRequest(username, "secret123", "Race User", username + "@example.com")).id();
            verifyEmailOf(username);

            List<Throwable> errors = runTogether(List.of(
                    () -> authService.changePassword(userId,
                            new ChangePasswordRequest("secret123", "new-secret456"), null, null),
                    () -> {
                        for (int j = 0; j < 40; j++) {
                            userService.updateProfile(userId, new UpdateProfileRequest("Name " + j));
                        }
                        return null;
                    }));

            assertThat(errors).isEmpty();
            authService.login(new LoginRequest(username, "new-secret456"), null, null);
            assertThat(userService.getProfile(userId).fullName()).isEqualTo("Name 39");
        }
    }

    private ResultActions update(Customer customer, String body) throws Exception {
        return mvc.perform(put("/users/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
