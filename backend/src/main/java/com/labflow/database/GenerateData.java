package com.labflow.database;

import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 启动参数 --app.generate-count=100000；生成历史预约，不占用当前设备。 */
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.seed-samples",havingValue="true")
@Component @Order(2)
public class GenerateData implements CommandLineRunner {
    private final Db db;
    private final TransactionTemplate transaction;
    @Value("${app.generate-count:0}") int count;
    public GenerateData(Db db,PlatformTransactionManager manager) {this.db=db;this.transaction=new TransactionTemplate(manager);}
    @Override public void run(String...args) {
        if(count<=0)return;
        if(count>2_000_000)throw new IllegalArgumentException("单表生成数量上限为 200 万");
        long start=System.nanoTime();LocalDateTime base=Db.now().minusYears(2).withHour(8).withMinute(0).withSecond(0);
        for(int shard=0;shard<4;shard++) {
            String table="reservation_"+shard;long device=shard==0?4:shard;
            long existing=db.count("SELECT COUNT(*) FROM "+table+" WHERE id>=8000000000 AND id<9000000000");
            for(int offset=(int)existing;offset<count;offset+=1000) {
                List<Object[]> batch=new ArrayList<>();
                for(int i=offset;i<Math.min(count,offset+1000);i++) {long id=8_000_000_000L+i*4L+shard;var time=base.plusMinutes(i*4L%525600);batch.add(new Object[]{id,device,i%2+3,time,time.plusHours(2),"[性能测试] 历史实验预约 "+i,"COMPLETED",time.minusDays(1),time});}
                transaction.executeWithoutResult(status -> db.jdbc.batchUpdate("INSERT INTO "+table+"(id,device_id,user_id,start_at,end_at,purpose,status,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)",batch));
            }
            System.out.println("DATASET "+table+" = "+db.count("SELECT COUNT(*) FROM "+table));
        }
        System.out.printf(Locale.ROOT,"DATASET generation completed in %.2f s%n",(System.nanoTime()-start)/1e9);
    }
}
