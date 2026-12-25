package com.labflow.integration;

import com.labflow.database.Db;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class ReservationPlanningIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Db db;

    @Test void concurrentSubmissionsCreateOnlyOneBookingForTheSameStudent() throws Exception {
        var student = login("student");
        var start = Db.now().plusDays(14);
        var booking = input(7, start, "并发重复预约");
        var gate = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Integer> submit = () -> {
                gate.await();
                return request("/reservations", booking, student).andReturn().getResponse().getStatus();
            };
            var first = executor.submit(submit);
            var second = executor.submit(submit);
            gate.countDown();
            assertEquals(List.of(200, 409), List.of(first.get(), second.get()).stream().sorted().toList());
        }
        assertEquals(1, db.count("SELECT COUNT(*) FROM reservation_all WHERE device_id=? AND start_at=?", 7, start));
    }

    @Test void manualBookingBlocksOverlappingRequestsAndStaleProposals() throws Exception {
        var student = login("student");
        var start = Db.now().plusDays(15);
        String draft = propose(7, start, "尚未提交的草案", student);
        long id = reserve(7, start, "首次提交", student);
        request("/reservations", input(7,start,"修改用途后重复提交"), student)
            .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(
                org.hamcrest.Matchers.containsString("重复预约")));
        request("/reservation-proposals/" + draft + "/confirm", null, student).andExpect(status().isConflict());
        request("/reservation-proposals",input(7,start,"新草案"),student).andExpect(status().isConflict());
        request("/reservations",input(7,start.minusMinutes(30),"开始前重叠"),student).andExpect(status().isConflict());
        request("/reservations",input(7,start.plusMinutes(30),"结束前重叠"),student).andExpect(status().isConflict());
        reserve(7, start.plusHours(1), "首尾相接", student);
        reserve(11, start, "另一台设备", student);
        request("/reservations/" + id + "/actions", Map.of("action","cancel"), student).andExpect(status().isOk());
        long approved = reserve(7, start, "取消后重约", student);
        approve(approved,login("admin"));
        request("/reservations",input(7,start,"已通过后重复提交"),student).andExpect(status().isConflict());
    }

    @Test void conflictingReschedulePreservesOriginalBooking() throws Exception {
        var student = login("student");
        var start = Db.now().plusDays(16);
        long id = reserve(7,start,"保留原预约",student);
        reserve(7,start.plusHours(2),"已申请时段",student);
        String path = "/reservations/" + id + "/reschedule";
        request(path,input(7,start.plusHours(2),"改到重复时段"),student).andExpect(status().isConflict());
        assertEquals("PENDING",db.one("SELECT status FROM reservation_all WHERE id=?",id).get("status"));
        request(path,input(7,start.plusMinutes(30),"允许与原记录部分重叠"),student).andExpect(status().isOk());
    }

    @Test void approvalReservesOnlyTheTimeSlotAndCheckoutCannotOverlapOwnPendingRequest() throws Exception {
        var student = login("student");
        var other = login("student2");
        var admin = login("admin");
        var start = Db.now().plusMinutes(30);
        long id = reserve(5,start,"预约待领取",student);
        approve(id,admin);
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=5").get("status"));
        assertEquals(0,db.count("SELECT COUNT(*) FROM loan WHERE reservation_id=?",id));
        availability(5,start,start.plusHours(1),other).andExpect(jsonPath("$.reason").value("NO_SLOT"));
        availability(5,start.plusHours(1),start.plusHours(2),other).andExpect(jsonPath("$.reason").value("AVAILABLE"));
        request("/reservations/"+id+"/actions",Map.of("action","borrow"),admin).andExpect(status().isOk());
        request("/reservations",input(5,start,"借用期间重复提交"),student).andExpect(status().isConflict());
        reserve(5,start.plusHours(1),"下一时段",student);
        request("/reservations/"+id+"/due",Map.of("dueAt",start.plusMinutes(90).toString()),student)
            .andExpect(status().isConflict());
    }

    @Test void availabilityReturnsFreeSlotsWithoutExposingOtherUsers() throws Exception {
        var student = login("student");
        var admin = login("admin");
        var start = Db.now().plusDays(6);
        long pending = reserve(7, start, "待审批申请", student);
        long occupied = reserve(7, start.plusHours(1), "已批准申请", student);
        approve(occupied, admin);

        var path = "/api/devices/7/availability";
        mvc.perform(get(path)
            .param("windowStart", start.toString()).param("windowEnd", start.plusHours(4).toString())
            .param("durationMinutes", "60")).andExpect(status().isUnauthorized());
        mvc.perform(get(path)
            .header("Authorization", "Bearer " + student)
            .param("windowStart", "invalid").param("windowEnd", start.plusHours(4).toString())
            .param("durationMinutes", "60")).andExpect(status().isBadRequest());

        var mine = read(availability(7, start, start.plusHours(4), student).andExpect(status().isOk()));
        assertEquals(2,mine.get("slots").size());
        assertEquals(start.plusHours(2),LocalDateTime.parse(mine.at("/slots/0/startAt").asText()));
        mvc.perform(get(path).header("Authorization","Bearer " + student)
            .param("windowStart",start.toString()).param("windowEnd",start.plusHours(1).toString())
            .param("durationMinutes","60").param("rescheduleId",String.valueOf(pending)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.slots.length()").value(1));
        JsonNode result = read(availability(7, start, start.plusHours(4), login("student2")).andExpect(status().isOk()));
        JsonNode slots = result.get("slots");
        assertEquals("AVAILABLE", result.get("reason").asText());
        assertEquals(3, slots.size());
        assertEquals(start, LocalDateTime.parse(slots.get(0).get("startAt").asText()));
        assertEquals(start.plusHours(1), LocalDateTime.parse(slots.get(0).get("endAt").asText()));
        assertEquals(start.plusHours(2), LocalDateTime.parse(slots.get(1).get("startAt").asText()));
        assertEquals(start.plusHours(3), LocalDateTime.parse(slots.get(2).get("startAt").asText()));
        assertEquals(2, slots.get(0).size());
    }

    @Test void confirmationIsOwnerBoundAndIdempotentUnderConcurrency() throws Exception {
        var student = login("student");
        var admin = login("admin");
        var start = Db.now().plusDays(8);
        String proposalId = propose(7, start, "重复提交检查", student);
        String path = "/reservation-proposals/" + proposalId + "/confirm";
        request(path, null, admin).andExpect(status().isNotFound());
        assertEquals(0, db.count("SELECT COUNT(*) FROM reservation_all WHERE purpose=?", "重复提交检查"));

        var gate = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                gate.await();
                return read(request(path, null, student).andExpect(status().isOk()));
            });
            var second = executor.submit(() -> {
                gate.await();
                return read(request(path, null, student).andExpect(status().isOk()));
            });
            gate.countDown();
            for (var result : List.of(first.get(), second.get())) {
                assertEquals("PENDING", result.get("status").asText());
                assertEquals(3, result.get("reservationId").asLong() % 4);
            }
            assertEquals(first.get().get("reservationId"), second.get().get("reservationId"));
        }
        assertEquals(1, db.count("SELECT COUNT(*) FROM reservation_all WHERE purpose=?", "重复提交检查"));
    }

    @Test void confirmationRechecksStaleSlotsAndExpiredProposals() throws Exception {
        var student = login("student");
        var admin = login("admin");
        var start = Db.now().plusDays(10);
        String occupied = propose(7, start, "待确认后被占用", student);
        String expired = propose(7, start.plusHours(2), "待确认后过期", student);
        approve(reserve(7, start, "其他已批准预约", student), admin);
        db.jdbc.update("UPDATE reservation_proposal SET expires_at=? WHERE id=?", Db.now().minusMinutes(1), expired);

        request("/reservation-proposals/" + occupied + "/confirm", null, student).andExpect(status().isConflict());
        request("/reservation-proposals/" + expired + "/confirm", null, student).andExpect(status().isGone());
        assertEquals(0, db.count("SELECT COUNT(*) FROM reservation_proposal WHERE id IN (?,?) AND reservation_id IS NOT NULL",
            occupied, expired));
    }

    @Test void managerCannotApproveOutsideManagedLaboratory() throws Exception {
        var student = login("student");
        var manager = login("manager");
        var admin = login("admin");
        long id = reserve(9, Db.now().plusDays(3), "跨实验室审批测试", student);
        request("/reservations/" + id + "/actions", Map.of("action","approve"), manager)
            .andExpect(status().isForbidden());
        assertEquals("PENDING", db.one("SELECT status FROM " + Db.shard(id) + " WHERE id=?", id).get("status"));
        approve(id, admin);
    }

    @Test void damagedReturnPublishesBothIdsAndBlocksBookingUntilRepair() throws Exception {
        var student = login("student");
        var admin = login("admin");
        var next = Db.now().plusDays(2);
        long loan = reserve(10, Db.now().plusMinutes(20), "异常归还测试", student);
        long upcoming = reserve(10, next, "将受维修影响的预约", student);
        approve(loan, admin);
        approve(upcoming, admin);
        String path = "/reservations/" + loan + "/actions";
        request(path, Map.of("action","borrow"), admin).andExpect(status().isOk());
        request(path, Map.of("action","return","condition","DAMAGED"), admin).andExpect(status().isBadRequest());
        assertEquals("BORROWED", db.one("SELECT status FROM equipment WHERE id=10").get("status"));
        assertEquals(1, db.count("SELECT COUNT(*) FROM loan WHERE reservation_id=? AND returned_at IS NULL", loan));

        JsonNode returned = read(request(path, Map.of("action","return","condition","DAMAGED","note","外壳损坏"),
            admin).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED")));
        long orderId = returned.get("maintenanceOrderId").asLong();
        String reportId = returned.get("reportId").asText();
        assertEquals("OPEN", db.one("SELECT status FROM maintenance_order WHERE id=?", orderId).get("status"));
        assertEquals("RESCHEDULE_REQUIRED",
            db.one("SELECT status FROM " + Db.shard(upcoming) + " WHERE id=?", upcoming).get("status"));
        JsonNode report = json.readTree(db.one("SELECT payload FROM equipment_report WHERE id=?", reportId)
            .get("payload").toString());
        assertEquals(orderId, report.get("maintenanceOrderId").asLong());
        assertEquals(loan, report.get("reservationId").asLong());
        availability(10, next, next.plusHours(2), student).andExpect(status().isOk())
            .andExpect(jsonPath("$.reason").value("MAINTENANCE")).andExpect(jsonPath("$.slots").isEmpty());
        request(path, Map.of("action","return","condition","DAMAGED","note","再次确认"), admin)
            .andExpect(status().isConflict());

        String repair = "/maintenance/" + orderId + "/actions";
        request(repair, Map.of("action","start"), admin).andExpect(status().isOk());
        request(repair, Map.of("action","complete","note","更换外壳"), admin).andExpect(status().isOk());
        availability(10, next, next.plusHours(2), student).andExpect(status().isOk())
            .andExpect(jsonPath("$.reason").value("AVAILABLE"));
    }

    private long reserve(long device, LocalDateTime start, String purpose, String token) throws Exception {
        return read(request("/reservations", input(device,start,purpose), token)
            .andExpect(status().isOk())).get("id").asLong();
    }

    private String propose(long device, LocalDateTime start, String purpose, String token) throws Exception {
        return read(request("/reservation-proposals", input(device,start,purpose), token)
            .andExpect(status().isOk())).get("proposalId").asText();
    }

    private Map<String,Object> input(long device, LocalDateTime start, String purpose) {
        return Map.of("deviceId",device,"startAt",start.toString(),"endAt",start.plusHours(1).toString(),"purpose",purpose);
    }

    private void approve(long id, String token) throws Exception {
        request("/reservations/" + id + "/actions", Map.of("action","approve"), token)
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
    }

    private ResultActions availability(long device, LocalDateTime start, LocalDateTime end, String token)
        throws Exception {
        return mvc.perform(get("/api/devices/" + device + "/availability")
            .header("Authorization","Bearer " + token).param("windowStart",start.toString())
            .param("windowEnd",end.toString()).param("durationMinutes","60"));
    }

    private String login(String username) throws Exception {
        return read(request("/auth/login", Map.of("username",username,"password","Labflow123!"), null)
            .andExpect(status().isOk())).get("token").asText();
    }

    private ResultActions request(String path, Object body, String token) throws Exception {
        var request = post("/api" + path);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mvc.perform(request);
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }
}
