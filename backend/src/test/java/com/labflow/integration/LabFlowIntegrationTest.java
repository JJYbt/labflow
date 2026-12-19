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
class LabFlowIntegrationTest {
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
    @Test void serverRejectsUnauthorizedAndOutOfScopeWrites() throws Exception {
        assertEquals(401,call("GET","/devices",null,null).status);
        var student=login("student");assertEquals(403,call("GET","/users",null,student).status);
        var manager=login("manager");
        var result=call("POST","/devices",Map.of("code","TEST-SCOPE","name","越权设备","model","test","categoryId",1,"labId",3,"description","scope test","tagIds",List.of(1)),manager);
        assertEquals(403,result.status);
    }
    @Test void deviceFiltersAndPagingReturnCorrectSubset() throws Exception {
        var token=login("student");var result=call("GET","/devices?category=1&size=2&page=1",null,token);
        assertEquals(200,result.status);assertEquals(2,result.body.get("items").size());assertTrue(result.body.get("total").asInt()>2);
        for(var item:result.body.get("items"))assertEquals(1,item.get("category_id").asInt());
    }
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
        assertEquals(200,call("POST","/reservations/"+id+"/actions",Map.of("action","return","condition","GOOD","note","验收通过"),admin).status);
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=9").get("status"));
        assertEquals(1,db.count("SELECT COUNT(*) FROM loan WHERE reservation_id=? AND returned_at IS NOT NULL",id));
        assertEquals(409,call("POST","/reservations/"+id+"/actions",Map.of("action","return","condition","GOOD"),admin).status);
        assertTrue(db.count("SELECT COUNT(*) FROM report_outbox WHERE payload LIKE ?","%\"reservationId\":"+id+"%")>0);
    }
    @Test void repairInvalidatesApprovedBookingsAndRestoresAvailability() throws Exception {
        var admin=login("admin");var start=Db.now().plusDays(4);
        long rid=call("POST","/reservations",Map.of("deviceId",10,"startAt",start.toString(),"endAt",start.plusHours(2).toString(),"purpose","维修联动测试"),admin).body.get("id").asLong();
        assertEquals(200,call("POST","/reservations/"+rid+"/actions",Map.of("action","approve"),admin).status);
        long mid=call("POST","/maintenance",Map.of("deviceId",10,"faultType","校准异常","description","温度测量漂移"),admin).body.get("id").asLong();
        assertEquals("RESCHEDULE_REQUIRED",db.one("SELECT status FROM "+Db.shard(rid)+" WHERE id=?",rid).get("status"));
        assertEquals(200,call("POST","/maintenance/"+mid+"/actions",Map.of("action","start"),admin).status);
        assertEquals(200,call("POST","/maintenance/"+mid+"/actions",Map.of("action","complete","note","重新校准，复测通过"),admin).status);
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=10").get("status"));
    }
}
