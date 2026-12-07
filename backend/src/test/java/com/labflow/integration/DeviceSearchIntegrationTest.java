package com.labflow.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:deviceSearch;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
    "app.data-dir=./target/device-search-test",
    "app.demo=true",
    "app.reports=file",
    "app.db-kind=h2"
})
@AutoConfigureMockMvc
@Transactional
class DeviceSearchIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    @Test
    void keywordMatchesNameModelOrCodeWithinSelectedCategoryAndStatus() throws Exception {
        addDevice("TEST-NAME", "Meter Q7probe X", "M1", 1, "AVAILABLE");
        addDevice("TEST-MODEL", "Meter", "M-Q7probe-B", 1, "AVAILABLE");
        addDevice("TEST-Q7probe-CODE", "Meter", "M3", 1, "AVAILABLE");
        addDevice("TEST-CATEGORY", "Meter Q7probe X", "M4", 2, "AVAILABLE");
        addDevice("TEST-STATUS", "Meter Q7probe X", "M5", 1, "MAINTENANCE");
        addDevice("TEST-KEYWORD", "Meter", "M6", 1, "AVAILABLE");

        var login = mvc.perform(post("/api/auth/demo").contentType(APPLICATION_JSON)
                .content("{\"username\":\"student\"}"))
            .andExpect(status().isOk()).andReturn();
        String token = json.readTree(login.getResponse().getContentAsByteArray()).get("token").asText();

        mvc.perform(get("/api/devices").header("Authorization", "Bearer " + token)
                .param("search", "Q7probe").param("category", "1").param("status", "AVAILABLE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.items[*].code", containsInAnyOrder(
                "TEST-NAME", "TEST-MODEL", "TEST-Q7probe-CODE")));
    }

    private void addDevice(String code, String name, String model, int category, String status) {
        jdbc.update("""
            INSERT INTO equipment (code, name, model, category_id, lab_id, status, description, image_url, created_at)
            VALUES (?, ?, ?, ?, 1, ?, '', '', CURRENT_TIMESTAMP)
            """, code, name, model, category, status);
    }
}
