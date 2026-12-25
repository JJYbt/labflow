package com.labflow.integration;

import com.labflow.database.Db;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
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
    @Test void adminCanCreateCatalogAndImmediatelyRegisterDevice() throws Exception {
        var admin = login("admin");
        var input = Map.of("name","测试实验室","location","测试楼 501");
        assertEquals(403, call("POST","/laboratories",input,login("manager")).status);
        assertEquals(403, call("POST","/categories",Map.of("name","测试类别"),login("student")).status);
        var lab = call("POST","/laboratories",input,admin);
        assertEquals(201, lab.status);
        assertEquals(409, call("POST","/laboratories",input,admin).status);
        var category = call("POST","/categories",Map.of("name","测试类别"),admin);
        assertEquals(201, category.status);
        var device = call("POST","/devices", Map.of("code","TEST-NEW","name","测试仪器","model","A",
            "categoryId",category.body.path("id").asLong(),"labId",lab.body.path("id").asLong(),"description",""),admin);
        assertEquals(200, device.status);
        assertEquals("测试实验室", device.body.path("lab_name").asText());
        assertEquals("AVAILABLE", device.body.path("status").asText());
    }

    @Test void teacherInventoryIsScopedBySession() throws Exception {
        for (int lab=1; lab<=5; lab++) {
            var teacher = login(lab==1 ? "manager" : "manager"+lab);
            var inventory = call("GET","/devices?size=30",null,teacher).body;
            long expected = db.count("SELECT COUNT(*) FROM equipment WHERE lab_id=?",lab);
            assertTrue(expected>0);
            assertEquals(expected,inventory.path("total").asLong());
            assertEquals(expected,call("GET","/dashboard",null,teacher).body.path("totalDevices").asLong());
            for (var d:inventory.path("items")) assertEquals(lab,d.path("lab_id").asInt());
            assertEquals(403,call("GET",lab==1?"/devices/2":"/devices/1",null,teacher).status);
        }
        assertEquals(200,call("GET","/devices/2",null,login("student")).status);
    }

    @Test void adminTablesCoverAllLabsAndReturnedLoans() throws Exception {
        var admin=login("admin");
        assertEquals(403,call("GET","/loans/history",null,login("manager")).status);
        assertEquals(403,call("GET","/loans/history",null,login("student")).status);
        assertEquals(db.count("SELECT COUNT(*) FROM reservation_all"),
            call("GET","/reservations",null,admin).body.path("total").asLong());
        var late=call("GET","/loans/history?scope=OVERDUE",null,admin).body;
        var current=call("GET","/loans/history?scope=CURRENT",null,admin).body;
        assertEquals(db.count("SELECT COUNT(*) FROM loan WHERE returned_at IS NULL"),
            late.path("total").asLong()+current.path("total").asLong());
        assertEquals(400,call("GET","/loans/history?scope=UNKNOWN",null,admin).status);
        var history=call("GET","/loans/history?page=1",null,admin).body;
        assertEquals(db.count("SELECT COUNT(*) FROM loan"),history.path("total").asLong());
        assertEquals(1,history.path("page").asInt());
        assertTrue(history.path("items").valueStream().anyMatch(l -> l.hasNonNull("returned_at")));
        assertTrue(history.path("items").valueStream().map(l -> l.path("lab_id").asLong()).distinct().count()>1);
    }

    @Test void deviceFiltersAndPagingReturnCorrectSubset() throws Exception {
        var token=login("student");var result=call("GET","/devices?category=1&size=2&page=1",null,token);
        assertEquals(200,result.status);assertEquals(2,result.body.get("items").size());assertTrue(result.body.get("total").asInt()>2);
        for(var item:result.body.get("items"))assertEquals(1,item.get("category_id").asInt());
    }
    @Test void simultaneousApprovalsAllowOnlyOneOverlappingReservation() throws Exception {
        var admin=login("admin");var student=login("student");var start=Db.now().plusDays(3);
        var input=Map.of("deviceId",11,"startAt",start.toString(),"endAt",start.plusHours(2).toString(),"purpose","并发冲突测试");
        long a=call("POST","/reservations",input,student).body.get("id").asLong();
        long b=call("POST","/reservations",input,login("student2")).body.get("id").asLong();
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
        var approved=call("GET","/dashboard",null,student).body;
        assertTrue(approved.get("updates").valueStream().anyMatch(r ->
            r.path("id").asLong()==id && "APPROVED".equals(r.path("status").asText())));
        assertFalse(approved.get("loans").valueStream().anyMatch(l -> l.path("reservation_id").asLong()==id));
        assertEquals(200,call("POST","/reservations/"+id+"/actions",Map.of("action","borrow"),admin).status);
        assertTrue(call("GET","/dashboard",null,student).body.get("loans").valueStream()
            .anyMatch(l -> l.path("reservation_id").asLong()==id));
        assertEquals("BORROWED",db.one("SELECT status FROM equipment WHERE id=9").get("status"));
        assertEquals(200,call("POST","/reservations/"+id+"/actions",Map.of("action","return","condition","GOOD","note","验收通过"),student).status);
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=9").get("status"));
        assertFalse(call("GET","/dashboard",null,student).body.get("loans").valueStream()
            .anyMatch(l -> l.path("reservation_id").asLong()==id));
        assertEquals(1,db.count("SELECT COUNT(*) FROM loan WHERE reservation_id=? AND returned_at IS NOT NULL",id));
        assertEquals(409,call("POST","/reservations/"+id+"/actions",Map.of("action","return","condition","GOOD"),admin).status);
        assertTrue(db.count("SELECT COUNT(*) FROM equipment_report WHERE payload LIKE ?","%\"reservationId\":"+id+"%")>0);
        assertEquals(3, db.count("SELECT COUNT(*) FROM state_audit WHERE reservation_id=?", id));
    }
    @Test void repairInvalidatesApprovedBookingsAndRestoresAvailability() throws Exception {
        var admin=login("admin");var start=Db.now().plusDays(4);
        long rid=call("POST","/reservations",Map.of("deviceId",10,"startAt",start.toString(),"endAt",start.plusHours(2).toString(),"purpose","维修联动测试"),admin).body.get("id").asLong();
        assertEquals(200,call("POST","/reservations/"+rid+"/actions",Map.of("action","approve"),admin).status);
        long mid=call("POST","/maintenance",Map.of("deviceId",10,"faultType","校准异常","description","温度测量漂移"),admin).body.get("id").asLong();
        assertEquals("RESCHEDULE_REQUIRED",db.one("SELECT status FROM "+Db.shard(rid)+" WHERE id=?",rid).get("status"));
        assertEquals(200,call("POST","/maintenance/"+mid+"/actions",Map.of("action","start"),admin).status);
        assertEquals(400,call("POST","/maintenance/"+mid+"/actions",Map.of("action","complete","note","复测失败",
            "checks",List.of(Map.of("name","功能复测","passed",false))),admin).status);
        assertEquals("IN_PROGRESS",db.one("SELECT status FROM maintenance_order WHERE id=?",mid).get("status"));
        assertEquals("MAINTENANCE",db.one("SELECT status FROM equipment WHERE id=10").get("status"));
        assertEquals(200,call("POST","/maintenance/"+mid+"/actions",Map.of("action","complete","note","重新校准，复测通过"),admin).status);
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=10").get("status"));
    }

    @Test void corruptedPngReturnsBadRequestWithoutAttachment() throws Exception {
        var admin=login("admin");
        long before=db.count("SELECT COUNT(*) FROM attachment");
        String boundary="LabFlowCorruptImageTest";
        var bytes=new java.io.ByteArrayOutputStream();
        bytes.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"broken.png\"\r\n"
            +"Content-Type: image/png\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        // A valid PNG signature with missing image data triggers the decoder error path.
        bytes.write(new byte[]{(byte)137,80,78,71,13,10,26,10});
        bytes.write(("\r\n--"+boundary+"--\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/uploads"))
            .header("Authorization","Bearer "+admin)
            .header("Content-Type","multipart/form-data; boundary="+boundary)
            .POST(HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray())).build();
        var response=client.send(req,HttpResponse.BodyHandlers.ofString());
        assertEquals(400,response.statusCode());
        assertEquals(before,db.count("SELECT COUNT(*) FROM attachment"));
    }

    @Test void studentRepairRequiresLabApproval() throws Exception {
        var student=login("student");
        var manager=login("manager3");
        var created=call("POST","/maintenance",Map.of("deviceId",2,"faultType","光学故障","description","目镜模糊"),student);
        assertEquals(200,created.status);
        var path="/maintenance/"+created.body.get("id").asLong()+"/actions";
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=2").get("status"));
        assertTrue(call("GET","/maintenance",null,manager).body.toString().contains("目镜模糊"));
        assertFalse(call("GET","/maintenance",null,login("student2")).body.toString().contains("目镜模糊"));
        assertEquals(403,call("POST",path,Map.of("action","start"),login("manager")).status);
        assertEquals(200,call("POST",path,Map.of("action","start"),manager).status);
        assertEquals("MAINTENANCE",db.one("SELECT status FROM equipment WHERE id=2").get("status"));
        assertEquals(200,call("POST",path,Map.of("action","complete","note","复测通过"),manager).status);
    }

    @Test void onlyAssignedManagerCanConfirmOverdueReturn() throws Exception {
        var student=login("student");
        var other=login("student2");
        var id=db.count("SELECT reservation_id FROM loan WHERE device_id=4 AND returned_at IS NULL");
        var path="/reservations/"+id;
        var newTime=Map.of("dueAt",Db.now().plusHours(4).toString());
        assertEquals(403,call("POST",path+"/due",newTime,other).status);
        assertEquals(200,call("POST",path+"/due",newTime,student).status);
        db.jdbc.update("UPDATE loan SET due_at=? WHERE reservation_id=?",Db.now().minusMinutes(1),id);
        assertEquals(409,call("POST",path+"/due",newTime,student).status);
        assertTrue(call("GET","/loans",null,login("manager3")).body.toString().contains("LF-004"));
        var body=Map.of("action","return","condition","GOOD");
        assertEquals(403,call("POST",path+"/actions",body,other).status);
        assertEquals(403,call("POST",path+"/actions",body,student).status);
        assertEquals(403,call("POST",path+"/actions",Map.of("action","return","condition","DAMAGED","note","异常"),student).status);
        assertEquals(403,call("POST",path+"/actions",body,login("manager")).status);
        assertEquals(403,call("POST",path+"/actions",body,login("admin")).status);
        assertEquals(1, db.count("SELECT COUNT(*) FROM loan WHERE reservation_id=? AND returned_at IS NULL",id));
        assertEquals("BORROWED",db.one("SELECT status FROM equipment WHERE id=4").get("status"));
        assertEquals(0,db.count("SELECT COUNT(*) FROM maintenance_order WHERE device_id=4"));
        var manager=login("manager3");
        var rows=call("GET","/reservations?status=BORROWED&deviceId=4",null,manager).body.get("items");
        assertTrue(java.time.LocalDateTime.parse(rows.get(0).get("due_at").asText()).isBefore(Db.now()));
        assertEquals(200,call("POST",path+"/actions",body,manager).status);
        assertEquals(409,call("POST",path+"/actions",body,manager).status);
        assertEquals("AVAILABLE",db.one("SELECT status FROM equipment WHERE id=4").get("status"));
        for(var row:call("GET","/loans",null,student).body) assertEquals(3,row.get("user_id").asInt());
    }

    @Test void monthlyDetailsAndReschedulingRespectScope() throws Exception {
        var student=login("student");
        var month=java.time.YearMonth.from(Db.now().minusMonths(1));
        var url="/stats/month?month="+month;
        assertEquals(403,call("GET",url,null,student).status);
        var rows=call("GET",url,null,login("manager3"));
        assertEquals(200,rows.status);
        assertFalse(rows.body.isEmpty());
        for(var row:rows.body) {
            assertTrue(row.get("borrowed_at").asText().startsWith(month.toString()));
            assertEquals(3,db.count("SELECT lab_id FROM equipment WHERE code=?",row.get("code").asText()));
        }
        var start=Db.now().plusDays(4);
        var input=Map.of("deviceId",12,"startAt",start.toString(),"endAt",start.plusHours(1).toString(),"purpose","样本检测");
        long id=call("POST","/reservations",input,student).body.get("id").asLong();
        var path="/reservations/"+id+"/reschedule";
        assertEquals(403,call("POST",path,input,login("student2")).status);
        assertEquals(409,call("POST",path,input,student).status);
        assertEquals("PENDING",db.one("SELECT status FROM "+Db.shard(id)+" WHERE id=?",id).get("status"));
        var changed = new HashMap<String,Object>(input);
        changed.put("endAt",start.plusHours(2).toString());
        assertEquals(200,call("POST",path,changed,student).status);
        assertEquals("CANCELLED",db.one("SELECT status FROM "+Db.shard(id)+" WHERE id=?",id).get("status"));
    }

    @Test void loginRequiresPasswordAndLogoutRevokesSession() throws Exception {
        var meta=call("GET","/meta",null,null).body;
        assertFalse(meta.has("demo") || meta.has("showAccounts"));
        assertEquals(404,call("POST","/auth/demo",Map.of("username","admin"),null).status);
        assertEquals(401,call("POST","/auth/login",Map.of("username","admin","password","wrong"),null).status);
        var token=login("admin");
        assertEquals(200,call("GET","/me",null,token).status);
        assertEquals(200,call("POST","/auth/logout",null,token).status);
        assertEquals(401,call("GET","/me",null,token).status);
    }
}
