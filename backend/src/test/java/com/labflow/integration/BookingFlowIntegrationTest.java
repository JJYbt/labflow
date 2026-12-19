package com.labflow.integration;

import com.labflow.database.Db;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties={"spring.datasource.url=jdbc:h2:mem:labflowtest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","app.data-dir=./target/test-data","app.demo=true","app.reports=file","app.db-kind=h2"})
class BookingFlowIntegrationTest {
    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired Db db;
    private final HttpClient client=HttpClient.newHttpClient();
    record Result(int status,JsonNode body) {}
    Result call(String method,String path,Object body,String token) throws Exception {
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api"+path));
        if(token!=null)b.header("Authorization","Bearer "+token);
        if(body!=null)b.header("Content-Type","application/json");
        b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        var r=client.send(b.build(),HttpResponse.BodyHandlers.ofString());return new Result(r.statusCode(),json.readTree(r.body()));
    }
    String login(String name) throws Exception {var r=call("POST","/auth/login",Map.of("username",name,"password","Labflow123!"),null);assertEquals(200,r.status);return r.body.get("token").asText();}
    @Test void simultaneousApprovalsAllowOnlyOneOverlappingReservation() throws Exception {
        var admin=login("admin");var student=login("student");var start=Db.now().plusDays(3);
        var input=Map.of("deviceId",11,"startAt",start.toString(),"endAt",start.plusHours(2).toString(),"purpose","并发冲突测试");
        long a=call("POST","/reservations",input,student).body.get("id").asLong(),b=call("POST","/reservations",input,student).body.get("id").asLong();
        var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var one=pool.submit(()->{gate.await();return call("POST","/reservations/"+a+"/actions",Map.of("action","approve"),admin).status;});
            var two=pool.submit(()->{gate.await();return call("POST","/reservations/"+b+"/actions",Map.of("action","approve"),admin).status;});
            gate.countDown();var statuses=new ArrayList<>(List.of(one.get(),two.get()));Collections.sort(statuses);assertEquals(List.of(200,409),statuses);
        }
        assertEquals(1,db.count("SELECT COUNT(*) FROM reservation_all WHERE id IN (?,?) AND status='APPROVED'",a,b));
    }
    @Test void fullBorrowReturnFlowIsAtomicAndRejectsDuplicateReturn() throws Exception {
        var admin=login("admin");var student=login("student");var start=Db.now().plusMinutes(20);
        long id=call("POST","/reservations",Map.of("deviceId",9,"startAt",start.toString(),"endAt",start.plusHours(2).toString(),"purpose","借还闭环测试"),student).body.get("id").asLong();
        assertEquals(200,call("POST","/reservations/"+id+"/actions",Map.of("action","approve"),admin).status);
        assertEquals(200,call("POST","/reservations/"+id+"/actions",Map.of("action","borrow"),admin).status);
        assertEquals("BORROWED",db.one("SELECT status FROM equipment WHERE id=9").get("status"));
        String path = "/reservations/" + id + "/actions";
        var inspection = Map.of("action", "return", "condition", "GOOD", "note", "验收通过");
        var returned = call("POST", path, inspection, admin);
        assertEquals(200, returned.status);
        String reportId = returned.body.required("reportId").asText();
        var report = db.one("SELECT payload, delivery_status FROM report_outbox WHERE id=?", reportId);
        assertEquals("PENDING", report.get("delivery_status"));
        JsonNode payload = json.readTree(report.get("payload").toString());
        assertEquals(id, payload.required("reservationId").asLong());
        assertEquals("GOOD", payload.required("condition").asText());
        assertEquals("验收通过", payload.required("notes").asText());

        long reportCount = db.count("SELECT COUNT(*) FROM report_outbox");
        assertEquals(409, call("POST", path, inspection, admin).status);
        assertEquals(reportCount, db.count("SELECT COUNT(*) FROM report_outbox"));
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=9").get("status"));
        assertEquals(1,db.count("SELECT COUNT(*) FROM loan WHERE reservation_id=? AND returned_at IS NOT NULL",id));
        assertEquals(List.of("APPROVED", "BORROWED", "COMPLETED"), db.jdbc.queryForList(
            "SELECT new_status FROM state_audit WHERE reservation_id=? ORDER BY id", String.class, id));
    }
}
