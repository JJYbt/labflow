package com.labflow.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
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

        mvc.perform(get("/api/devices").header("Authorization", studentAuthorization())
                .param("search", "Q7probe").param("category", "1").param("status", "AVAILABLE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.items[*].code", containsInAnyOrder(
                "TEST-NAME", "TEST-MODEL", "TEST-Q7probe-CODE")));
    }

    @Test
    void pagedDevicesKeepTheirOwnTagsWhenOpenedInDetail() throws Exception {
        addDevice("PAGE-A", "PageFixture", "M1", 1, "AVAILABLE");
        addDevice("PAGE-B", "PageFixture", "M2", 1, "AVAILABLE");
        addDevice("PAGE-C", "PageFixture", "M3", 1, "AVAILABLE");
        jdbc.update("INSERT INTO tag (id, name) VALUES (901, 'Optics'), (902, 'Portable')");
        jdbc.update("""
            INSERT INTO equipment_tag (equipment_id, tag_id)
            SELECT e.id, t.id FROM equipment e CROSS JOIN tag t
            WHERE (e.code = 'PAGE-A' AND t.id IN (901, 902)) OR (e.code = 'PAGE-C' AND t.id = 902)
            """);

        String authorization = studentAuthorization();
        JsonNode first = devicePage(authorization, 0);
        JsonNode second = devicePage(authorization, 1);
        assertThat(first.size()).isEqualTo(2);
        assertThat(second.size()).isEqualTo(1);
        checkDevice(authorization, first.get(0), "PAGE-A", "Optics", "Portable");
        checkDevice(authorization, first.get(1), "PAGE-B");
        checkDevice(authorization, second.get(0), "PAGE-C", "Portable");
    }

    private String studentAuthorization() throws Exception {
        var response = mvc.perform(post("/api/auth/demo").contentType(APPLICATION_JSON)
                .content("{\"username\":\"student\"}"))
            .andExpect(status().isOk()).andReturn().getResponse();
        return "Bearer " + json.readTree(response.getContentAsByteArray()).get("token").asText();
    }

    private JsonNode devicePage(String authorization, int page) throws Exception {
        var response = mvc.perform(get("/api/devices").header("Authorization", authorization)
                .param("search", "PageFixture").param("size", "2").param("page", Integer.toString(page)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(page))
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.items").isArray())
            .andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).get("items");
    }

    private void checkDevice(String authorization, JsonNode item, String code, String... tags) throws Exception {
        assertThat(item.get("code").asText()).isEqualTo(code);
        assertThat(item.get("tags").isArray()).isTrue();
        assertThat(json.convertValue(item.get("tags"), String[].class)).containsExactlyInAnyOrder(tags);
        long id = item.get("id").longValue();
        var response = mvc.perform(get("/api/devices/{id}", id).header("Authorization", authorization))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(code))
            .andExpect(jsonPath("$.tags").isArray())
            .andReturn().getResponse();
        JsonNode detail = json.readTree(response.getContentAsByteArray());
        assertThat(detail.get("id").longValue()).isEqualTo(id);
        assertThat(json.convertValue(detail.get("tags"), String[].class)).containsExactlyInAnyOrder(tags);
    }

    private void addDevice(String code, String name, String model, int category, String status) {
        jdbc.update("""
            INSERT INTO equipment (code, name, model, category_id, lab_id, status, description, image_url, created_at)
            VALUES (?, ?, ?, ?, 1, ?, '', '', CURRENT_TIMESTAMP)
            """, code, name, model, category, status);
    }
}
