package org.lpu.nors.codes.asset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
class InventoryApiIT {

    private static final String JDBC_URL;
    private static final String JDBC_USER;
    private static final String JDBC_PASSWORD;

    static {
        String external = System.getenv("IT_JDBC_URL");
        if (external != null && !external.isBlank()) {
            JDBC_URL = external;
            JDBC_USER = System.getenv().getOrDefault("IT_JDBC_USER", "postgres");
            JDBC_PASSWORD = System.getenv().getOrDefault("IT_JDBC_PASSWORD", "postgres");
        } else {
            PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
            postgres.start();
            JDBC_URL = postgres.getJdbcUrl();
            JDBC_USER = postgres.getUsername();
            JDBC_PASSWORD = postgres.getPassword();
        }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> JDBC_URL);
        registry.add("spring.datasource.username", () -> JDBC_USER);
        registry.add("spring.datasource.password", () -> JDBC_PASSWORD);
        registry.add("app.gate-attendance.db-host", () -> "");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void phaseOneInventoryFlowRespectsCustodyAndHistoryConstraints() throws Exception {
        String admin = token("admin", "ChangeMe123!");
        mockMvc.perform(get("/api/audit-logs")).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"officer","password":"Officer123!","role":"ASSET_OFFICER"}
                                """))
                .andExpect(status().isCreated());
        String officer = token("officer", "Officer123!");
        mockMvc.perform(get("/api/users").header("Authorization", officer)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/personnel")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNo":"X","name":"Nope","active":true}
                                """))
                .andExpect(status().isForbidden());

        String departmentId = json(mockMvc.perform(post("/api/departments")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"MISD","name":"Management Information Systems"}
                                """))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();

        String anaId = json(mockMvc.perform(post("/api/personnel")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNo":"E-1","name":"Ana Santos","departmentId":"%s","active":true}
                                """.formatted(departmentId)))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();
        String benId = json(mockMvc.perform(post("/api/personnel")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNo":"E-2","name":"Ben Reyes","departmentId":"%s","active":true}
                                """.formatted(departmentId)))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "people.csv",
                "text/csv",
                """
                        employeeNo,name,department,position,email
                        E-1,Ana From File,MISD,Officer,ana@lpulaguna.edu.ph
                        E-3,Cara Lim,Library,Staff,cara@lpulaguna.edu.ph
                        """.getBytes(StandardCharsets.UTF_8)
        );
        JsonNode imported = json(mockMvc.perform(multipart("/api/personnel/import")
                        .file(file)
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(imported.get("created").asInt()).isEqualTo(1);
        assertThat(imported.get("duplicates").asInt()).isEqualTo(1);

        mockMvc.perform(post("/api/assets")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetTag":"PC-1","category":"COMPUTER","description":"Desktop","departmentId":"%s","status":"IN_SERVICE"}
                                """.formatted(departmentId)))
                .andExpect(status().isBadRequest());

        JsonNode computer = json(mockMvc.perform(post("/api/assets")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"PC-1",
                                  "category":"COMPUTER",
                                  "description":"Desktop system unit",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "acquiredOn":"2024-06-15",
                                  "brand":"Lenovo",
                                  "model":"ThinkCentre",
                                  "serialNumber":"SN-PC-1",
                                  "includeMouse":true,
                                  "includeKeyboard":true,
                                  "includeMonitor":true,
                                  "specification":{"formFactor":"DESKTOP","processor":"i5"}
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isCreated())
                .andReturn());
        String computerId = computer.get("id").asText();
        assertThat(computer.get("acquiredOn").asText()).isEqualTo("2024-06-15");
        assertThat(computer.get("specification").has("includesMouse")).isFalse();
        JsonNode withComputer = json(mockMvc.perform(get("/api/assets")
                        .param("q", "PC-1")
                        .param("size", "20")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertSeparatePeripheral(withComputer, "PC-1-M", "MOUSE", computerId);
        assertSeparatePeripheral(withComputer, "PC-1-K", "KEYBOARD", computerId);
        assertSeparatePeripheral(withComputer, "PC-1-MON", "MONITOR", computerId);
        JsonNode lookedUp = json(mockMvc.perform(get("/api/assets/lookup")
                        .param("code", "PC-1")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(lookedUp.get("id").asText()).isEqualTo(computerId);
        JsonNode serialLookup = json(mockMvc.perform(get("/api/assets/lookup")
                        .param("code", "SN-PC-1")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(serialLookup.get("assetTag").asText()).isEqualTo("PC-1");
        mockMvc.perform(get("/api/assets/next-tag").header("Authorization", officer))
                .andExpect(status().isOk());

        JsonNode disposal = json(mockMvc.perform(post("/api/assets/" + computerId + "/retire")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Hold"}
                                """))
                .andExpect(status().isOk())
                .andReturn());
        mockMvc.perform(post("/api/disposals/" + disposal.get("id").asText() + "/approve")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/assets/" + computerId + "/unretire")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_SERVICE"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/assets/" + computerId)
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"PC-1",
                                  "category":"COMPUTER",
                                  "description":"Desktop system unit",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "acquiredOn":"2024-06-15",
                                  "specification":{"formFactor":"DESKTOP","processor":"i5"}
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/disposals/" + disposal.get("id").asText() + "/approve")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/disposals/" + disposal.get("id").asText() + "/complete")
                        .header("Authorization", admin))
                .andExpect(status().isOk());
        JsonNode restored = json(mockMvc.perform(post("/api/assets/" + computerId + "/unretire")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_SERVICE"}
                                """))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(restored.get("status").asText()).isEqualTo("IN_SERVICE");
        assertThat(restored.get("retiredAt").isNull()).isTrue();

        mockMvc.perform(post("/api/assets")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"AIO-1",
                                  "category":"COMPUTER",
                                  "description":"All-in-one",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "includeMouse":true,
                                  "includeKeyboard":true,
                                  "includeMonitor":true,
                                  "specification":{"formFactor":"AIO"}
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isCreated());
        JsonNode allInOne = json(mockMvc.perform(get("/api/assets")
                        .param("q", "AIO-1")
                        .param("size", "20")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(allInOne.get("records")).hasSize(3);
        assertThat(tags(allInOne)).contains("AIO-1", "AIO-1-M", "AIO-1-K").doesNotContain("AIO-1-MON");

        mockMvc.perform(post("/api/assets")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"MO-1",
                                  "category":"MOUSE",
                                  "description":"Mouse",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "specification":{"formFactor":"DESKTOP"}
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isBadRequest());

        String mouseId = json(mockMvc.perform(post("/api/assets")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetTag":"MO-1","category":"MOUSE","description":"Mouse","departmentId":"%s","status":"IN_SERVICE"}
                                """.formatted(departmentId)))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();

        mockMvc.perform(post("/api/assets/" + mouseId + "/assignments")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"personnelId":"%s"}
                                """.formatted(anaId)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/assets/" + mouseId + "/assignments")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"personnelId":"%s"}
                                """.formatted(benId)))
                .andExpect(status().isCreated());

        JsonNode history = json(mockMvc.perform(get("/api/assets/" + mouseId + "/assignments")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(history).hasSize(2);
        JsonNode active = null;
        JsonNode closed = null;
        for (JsonNode row : history) {
            if (row.get("active").asBoolean()) {
                active = row;
            } else {
                closed = row;
            }
        }
        assertThat(active).isNotNull();
        assertThat(closed).isNotNull();
        assertThat(active.get("employeeNo").asText()).isEqualTo("E-2");
        assertThat(active.get("personnelName").asText()).isEqualTo("Ben Reyes");
        assertThat(closed.get("personnelName").asText()).isEqualTo("Ana Santos");
        mockMvc.perform(get("/api/personnel/directory").header("Authorization", officer))
                .andExpect(status().isServiceUnavailable());
        mockMvc.perform(post("/api/assets/" + mouseId + "/assignments")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeNo\":\"E-REMOTE\"}"))
                .andExpect(status().isServiceUnavailable());
        JsonNode historyWhileDirectoryDown = json(mockMvc.perform(get("/api/assets/" + mouseId + "/assignments")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(historyWhileDirectoryDown).hasSize(2);
        assertThat(historyWhileDirectoryDown.toString()).contains("Ana Santos", "Ben Reyes");
        String closedAssignmentId = closed.get("id").asText();

        JsonNode assignedMouse = json(mockMvc.perform(get("/api/assets/" + mouseId)
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(assignedMouse.get("departmentName").asText()).isEqualTo("Management Information Systems");

        String noDepartmentId = json(mockMvc.perform(post("/api/personnel")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNo":"E-0","name":"No Department","active":true}
                                """))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();
        mockMvc.perform(post("/api/assets/" + computerId + "/assignments")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"personnelId":"%s"}
                                """.formatted(noDepartmentId)))
                .andExpect(status().isConflict());

        String libraryId = json(mockMvc.perform(post("/api/departments")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"LIBS","name":"Library Services"}
                                """))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();
        String librarianId = json(mockMvc.perform(post("/api/personnel")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeNo":"E-9","name":"Liza Cruz","departmentId":"%s","active":true}
                                """.formatted(libraryId)))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();
        String computerAssignmentId = json(mockMvc.perform(post("/api/assets/" + computerId + "/assignments")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"personnelId":"%s"}
                                """.formatted(librarianId)))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();
        JsonNode movedComputer = json(mockMvc.perform(get("/api/assets/" + computerId)
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(movedComputer.get("departmentName").asText()).isEqualTo("Library Services");
        assertThat(movedComputer.get("specification").get("processor").asText()).isEqualTo("i5");
        assertThat(movedComputer.get("acquiredOn").asText()).isEqualTo("2024-06-15");
        JsonNode mouseStillSeparate = json(mockMvc.perform(get("/api/assets")
                        .param("q", "PC-1-M")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(findTag(mouseStillSeparate, "PC-1-M").get("departmentName").asText())
                .isEqualTo("Management Information Systems");
        mockMvc.perform(post("/api/assignments/" + computerAssignmentId + "/release")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Checked the department move"}
                                """))
                .andExpect(status().isOk());

        assertThatThrownBy(() -> jdbcTemplate.update("delete from assets where id = cast(? as uuid)", mouseId))
                .hasMessageContaining("cannot be deleted");
        assertThatThrownBy(() -> jdbcTemplate.update(
                "update asset_assignments set personnel_id = cast(? as uuid) where id = cast(? as uuid)",
                benId,
                closedAssignmentId
        )).hasMessageContaining("cannot be overwritten");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into asset_assignments
                    (id, asset_id, personnel_id, assigned_at, assigned_by)
                select gen_random_uuid(), cast(? as uuid), cast(? as uuid), now(), id from user_accounts where username = 'admin'
                """, mouseId, anaId)).hasMessageContaining("duplicate key");

        String recommendationId = json(mockMvc.perform(post("/api/recommendations")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "departmentId":"%s",
                                  "personnelId":"%s",
                                  "purpose":"Recommend the desktop for the new officer.",
                                  "lines":[{"assetId":"%s","remarks":"System unit"}]
                                }
                                """.formatted(departmentId, benId, computerId)))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();
        mockMvc.perform(post("/api/recommendations/" + recommendationId + "/issue")
                        .header("Authorization", officer))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/recommendations/" + recommendationId)
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "departmentId":"%s",
                                  "purpose":"Changed after issue",
                                  "lines":[{"assetId":"%s"}]
                                }
                                """.formatted(departmentId, computerId)))
                .andExpect(status().isConflict());

        byte[] pdf = mockMvc.perform(get("/api/recommendations/" + recommendationId + "/pdf")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        mockMvc.perform(patch("/api/assets/" + computerId)
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"PC-1",
                                  "category":"COMPUTER",
                                  "description":"Desktop system unit",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "acquiredOn":"2024-07-01",
                                  "brand":"Acer",
                                  "model":"Veriton",
                                  "serialNumber":"SN-NEW",
                                  "includeMouse":true,
                                  "includeMonitor":false,
                                  "specification":{"formFactor":"DESKTOP","processor":"i5"}
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isOk());
        JsonNode stillComputer = json(mockMvc.perform(get("/api/assets")
                        .param("q", "PC-1")
                        .param("size", "20")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(tags(stillComputer)).containsOnlyOnce("PC-1-M").contains("PC-1-K").doesNotContain("PC-1-MON");
        assertThat(findTag(stillComputer, "PC-1-M").get("brand").asText()).isEqualTo("Acer");
        assertThat(findTag(stillComputer, "PC-1-M").get("model").asText()).isEqualTo("Veriton");
        assertThat(findTag(stillComputer, "PC-1-M").get("serialNumber").asText()).isEqualTo("SN-NEW");
        assertThat(findTag(stillComputer, "PC-1-M").get("acquiredOn").asText()).isEqualTo("2024-07-01");
        assertThat(findTag(stillComputer, "PC-1-K").get("acquiredOn").asText()).isEqualTo("2024-07-01");
        assertThat(findTag(stillComputer, "PC-1-K").get("serialNumber").asText()).isEqualTo("SN-NEW");
        String aioId = null;
        for (JsonNode row : allInOne.get("records")) {
            if ("AIO-1".equals(row.get("assetTag").asText())) {
                aioId = row.get("id").asText();
            }
        }
        mockMvc.perform(patch("/api/assets/" + aioId)
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"AIO-1",
                                  "category":"COMPUTER",
                                  "description":"All-in-one",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "includeMonitor":true,
                                  "specification":{"formFactor":"AIO"}
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isOk());
        JsonNode stillAllInOne = json(mockMvc.perform(get("/api/assets")
                        .param("q", "AIO-1")
                        .param("size", "20")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(tags(stillAllInOne)).doesNotContain("AIO-1-MON");
        mockMvc.perform(patch("/api/assets/" + aioId)
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"AIO-1",
                                  "category":"COMPUTER",
                                  "description":"All-in-one",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "includeMonitor":true,
                                  "specification":{"formFactor":"DESKTOP"}
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isOk());
        JsonNode withEditedMonitor = json(mockMvc.perform(get("/api/assets")
                        .param("q", "AIO-1")
                        .param("size", "20")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode editedMonitor = findTag(withEditedMonitor, "AIO-1-MON");
        assertThat(editedMonitor.get("id").asText()).isNotEqualTo(aioId);
        assertThat(editedMonitor.get("category").asText()).isEqualTo("MONITOR");
        assertThat(editedMonitor.get("specification").isNull()).isTrue();
        assertThat(editedMonitor.get("departmentName").asText()).isEqualTo("Management Information Systems");
        assertThat(editedMonitor.get("custodianId").isNull()).isTrue();

        JsonNode benAssets = json(mockMvc.perform(get("/api/personnel/" + benId + "/assignments")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(benAssets.get("name").asText()).isEqualTo("Ben Reyes");
        assertThat(benAssets.get("assets")).hasSize(1);
        assertThat(benAssets.get("assets").get(0).get("assetTag").asText()).isEqualTo("MO-1");
        JsonNode departmentAssets = json(mockMvc.perform(get("/api/departments/" + departmentId + "/accountability")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(departmentAssets.get("departmentName").asText()).isEqualTo("Management Information Systems");
        boolean sawBen = false;
        boolean sawAna = false;
        for (JsonNode employee : departmentAssets.get("employees")) {
            if ("Ben Reyes".equals(employee.get("name").asText())) {
                sawBen = true;
                assertThat(employee.get("assets")).hasSize(1);
                assertThat(employee.get("assets").get(0).get("assetTag").asText()).isEqualTo("MO-1");
            }
            if ("E-1".equals(employee.get("employeeNo").asText())) {
                sawAna = true;
                assertThat(employee.get("assets")).isEmpty();
            }
        }
        assertThat(sawBen).isTrue();
        assertThat(sawAna).isTrue();

        String agingPurchase = LocalDate.now().minusYears(4).minusDays(1).toString();
        mockMvc.perform(patch("/api/assets/" + mouseId)
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"MO-1",
                                  "category":"MOUSE",
                                  "description":"Mouse",
                                  "departmentId":"%s",
                                  "status":"IN_SERVICE",
                                  "acquiredOn":"%s"
                                }
                                """.formatted(departmentId, agingPurchase)))
                .andExpect(status().isOk());

        JsonNode dashboard = json(mockMvc.perform(get("/api/dashboard").header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(dashboard.get("totalAssets").asLong()).isEqualTo(8);
        assertThat(dashboard.get("nearingEndOfLife")).hasSize(1);
        JsonNode aging = dashboard.get("nearingEndOfLife").get(0);
        assertThat(aging.get("assetTag").asText()).isEqualTo("MO-1");
        assertThat(aging.get("acquiredOn").asText()).isEqualTo(agingPurchase);
        assertThat(aging.get("endOfLife").asText()).isEqualTo(LocalDate.parse(agingPurchase).plusYears(5).toString());
        assertThat(aging.get("past").asBoolean()).isFalse();
        assertThat(dashboard.get("assigned").asLong()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select count(*) from assets", Integer.class)).isEqualTo(8);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from asset_assignments where released_at is null",
                Integer.class
        )).isEqualTo(1);

        JsonNode types = json(mockMvc.perform(get("/api/asset-types").header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(types.toString()).contains("SERVER", "SWITCH", "COMPUTER");

        String locationId = json(mockMvc.perform(post("/api/locations")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"building":"Main","room":"Server Room","active":true}
                                """))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asText();

        JsonNode server = json(mockMvc.perform(post("/api/assets")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assetTag":"SRV-1",
                                  "category":"SERVER",
                                  "description":"Campus server",
                                  "departmentId":"%s",
                                  "locationId":"%s",
                                  "status":"IN_STOCK",
                                  "acquiredOn":"%s",
                                  "warrantyEnd":"%s"
                                }
                                """.formatted(departmentId, locationId, LocalDate.now().minusYears(6), LocalDate.now().plusDays(20))))
                .andExpect(status().isCreated())
                .andReturn());
        assertThat(server.get("assetTypeName").asText()).isEqualTo("Server");
        assertThat(server.get("endOfLife").asText()).isEqualTo(LocalDate.now().minusYears(6).plusYears(7).toString());
        String serverId = server.get("id").asText();

        JsonNode maintenance = json(mockMvc.perform(post("/api/maintenance")
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assetId":"%s","kind":"CORRECTIVE","summary":"Replace failed disk"}
                                """.formatted(serverId)))
                .andExpect(status().isCreated())
                .andReturn());
        JsonNode inRepair = json(mockMvc.perform(get("/api/assets/" + serverId).header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(inRepair.get("status").asText()).isEqualTo("IN_REPAIR");
        mockMvc.perform(patch("/api/maintenance/" + maintenance.get("id").asText())
                        .header("Authorization", officer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED"}
                                """))
                .andExpect(status().isOk());
        JsonNode repaired = json(mockMvc.perform(get("/api/assets/" + serverId).header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(repaired.get("status").asText()).isEqualTo("IN_STOCK");

        JsonNode timeline = json(mockMvc.perform(get("/api/assets/" + serverId + "/lifecycle")
                        .header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(timeline.toString()).contains("REGISTERED", "MAINTENANCE_OPENED", "MAINTENANCE_CLOSED");

        mockMvc.perform(post("/api/notifications/scan").header("Authorization", officer))
                .andExpect(status().isForbidden());
        JsonNode firstScan = json(mockMvc.perform(post("/api/notifications/scan").header("Authorization", admin))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(firstScan.get("created").asInt()).isGreaterThan(0);
        JsonNode secondScan = json(mockMvc.perform(post("/api/notifications/scan").header("Authorization", admin))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(secondScan.get("created").asInt()).isEqualTo(0);
        JsonNode notices = json(mockMvc.perform(get("/api/notifications").header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(notices.toString()).contains("SRV-1");
        JsonNode unread = json(mockMvc.perform(get("/api/notifications/unread-count").header("Authorization", officer))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(unread.get("unread").asLong()).isGreaterThan(0);
    }

    private static void assertSeparatePeripheral(JsonNode page, String tag, String category, String computerId) {
        JsonNode row = findTag(page, tag);
        assertThat(row.get("id").asText()).isNotEqualTo(computerId);
        assertThat(row.get("category").asText()).isEqualTo(category);
        assertThat(row.get("specification").isNull()).isTrue();
        assertThat(row.get("acquiredOn").asText()).isEqualTo("2024-06-15");
        assertThat(row.get("brand").asText()).isEqualTo("Lenovo");
        assertThat(row.get("model").asText()).isEqualTo("ThinkCentre");
        assertThat(row.get("serialNumber").asText()).isEqualTo("SN-PC-1");
        assertThat(row.get("departmentName").asText()).isEqualTo("Management Information Systems");
        assertThat(row.get("custodianId").isNull()).isTrue();
    }

    private static JsonNode findTag(JsonNode page, String tag) {
        for (JsonNode row : page.get("records")) {
            if (tag.equals(row.get("assetTag").asText())) {
                return row;
            }
        }
        throw new AssertionError("Missing asset " + tag);
    }

    private static java.util.List<String> tags(JsonNode page) {
        java.util.List<String> tags = new java.util.ArrayList<>();
        for (JsonNode row : page.get("records")) {
            tags.add(row.get("assetTag").asText());
        }
        return tags;
    }

    private String token(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
