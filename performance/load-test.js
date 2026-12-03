import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';
const base=__ENV.BASE_URL || 'http://127.0.0.1:8080';
const pageLatency=new Trend('reservation_page_ms',true);
const deviceLatency=new Trend('device_list_ms',true);
export const options={
  stages:[{duration:'5s',target:5},{duration:'20s',target:15},{duration:'5s',target:0}],
  thresholds:{http_req_failed:['rate<0.01'],checks:['rate>0.99'],reservation_page_ms:['p(95)<1500']},
  summaryTrendStats:['avg','min','med','max','p(90)','p(95)','p(99)']
};
export function setup(){
  const meta=http.get(base+'/api/meta').json();
  const login=http.post(base+'/api/auth/login',JSON.stringify({username:__ENV.LABFLOW_USERNAME||'admin',password:__ENV.LABFLOW_PASSWORD||'Labflow123!'}),{headers:{'Content-Type':'application/json'}});
  if(login.status!==200)throw new Error('登录失败，请检查测试账号');
  const token=login.json('token');
  const stats=http.get(base+'/api/stats',{headers:{Authorization:'Bearer '+token}});
  const shards=stats.json('shards');
  console.log(JSON.stringify({testEnvironment:meta,shards}));
  if(__ENV.REQUIRE_LARGE_DATA==='true' && !shards.every(x=>x.count>=100000))throw new Error('每个分表必须至少 100000 条记录');
  return {token};
}
export default function(data){
  const params={headers:{Authorization:'Bearer '+data.token}};
  const devices=http.get(base+'/api/devices?size=6&page=0',params);deviceLatency.add(devices.timings.duration);
  check(devices,{'设备分页返回 200':r=>r.status===200,'设备分页包含 items':r=>r.status===200&&Array.isArray(r.json('items'))});
  // deviceId 可直接定位单个分表；同一脚本也测跨分表查询。
  const routed=__ITER%2===0?'&deviceId=1':'';
  const res=http.get(base+'/api/reservations?size=8&page='+(__ITER%10)+routed,params);pageLatency.add(res.timings.duration);
  check(res,{'预约查询返回 200':r=>r.status===200,'分页条数不超过 8':r=>r.status===200&&r.json('items').length<=8});
  sleep(.2);
}
export function handleSummary(data){const report={...data};delete report.setup_data;return {'performance/results/k6-summary.json':JSON.stringify(report,null,2),stdout:JSON.stringify({requests:data.metrics.http_reqs.values.count,failureRate:data.metrics.http_req_failed.values.rate,reservation:data.metrics.reservation_page_ms.values,devices:data.metrics.device_list_ms.values},null,2)+'\n'};}
