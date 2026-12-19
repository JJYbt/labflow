package com.labflow.integration;

import com.labflow.database.Db;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties={
    "spring.datasource.url=jdbc:h2:mem:user-management;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "app.data-dir=./target/user-management-test-data",
    "app.demo=false",
    "app.reports=file",
    "app.db-kind=h2"
})
class UserManagementIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Db db;

    @Test void administratorCreatesAccountThatCanLogInWithAssignedRoles() throws Exception {
        String admin = tokenFor("admin");
        String username = "account-creation-test";
        String password = "Labflow-QA-135!";
        var input = Map.of("username", username, "name", "测试成员", "password", password,
            "roles", List.of("MANAGER", "STUDENT"), "labId", 2);

        String response = createUser(input, admin).andExpect(status().isCreated())
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).get("id").asLong();
        assertNotEquals(password, db.one("SELECT password_hash FROM app_user WHERE id=?", id).get("password_hash"));
        assertEquals(2, db.count("SELECT COUNT(*) FROM user_role WHERE user_id=?", id));
        login(username, "wrong-password").andExpect(status().isUnauthorized());
        login(username, password).andExpect(status().isOk())
            .andExpect(jsonPath("$.user.username").value(username))
            .andExpect(jsonPath("$.user.labId").value(2))
            .andExpect(jsonPath("$.user.roles.length()").value(2));

        createUser(input, admin).andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("该账号已存在"));
        assertEquals(1, db.count("SELECT COUNT(*) FROM app_user WHERE username=?", username));
    }

    @Test void rejectsUnauthorizedCreationAndManagerWithoutValidLaboratory() throws Exception {
        String username = "rejected-account-test";
        var input = Map.of("username", username, "name", "测试成员", "password", "Labflow-QA-246!",
            "roles", List.of("MANAGER"));
        createUser(input, null).andExpect(status().isUnauthorized());
        createUser(input, tokenFor("student")).andExpect(status().isForbidden());
        createUser(input, tokenFor("manager")).andExpect(status().isForbidden());

        String admin = tokenFor("admin");
        createUser(input, admin).andExpect(status().isBadRequest());
        var invalidLabInput = new java.util.HashMap<String,Object>(input);
        invalidLabInput.put("labId", 999);
        createUser(invalidLabInput, admin).andExpect(status().isBadRequest());
        assertEquals(0, db.count("SELECT COUNT(*) FROM app_user WHERE username=?", username));
    }

    private String tokenFor(String username) throws Exception {
        String response = login(username, "Labflow123!").andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("token").asText();
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(jsonPost("/api/auth/login", Map.of("username", username, "password", password)));
    }

    private ResultActions createUser(Map<String,?> input, String token) throws Exception {
        var request = jsonPost("/api/users", input);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mvc.perform(request);
    }

    private MockHttpServletRequestBuilder jsonPost(String path, Object body) throws Exception {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
    }
}
