"""使用标准库验证真实 HTTP 接口；会新增独立的 QA 设备与业务记录。"""
import argparse,base64,concurrent.futures,datetime,json,struct,time,urllib.request,urllib.error,zlib
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--base',default='http://127.0.0.1:8081');p.add_argument('--require-large-data',action='store_true');p.add_argument('--output',default='performance/results/api-smoke.json');args=p.parse_args()
evidence=[]
def call(method,path,body=None,token=None):
    headers={}
    if token:headers['Authorization']='Bearer '+token
    if body is not None:headers['Content-Type']='application/json';body=json.dumps(body,ensure_ascii=False).encode()
    req=urllib.request.Request(args.base+'/api'+path,data=body,headers=headers,method=method)
    try:
        with urllib.request.urlopen(req,timeout=30) as r:return r.status,json.load(r)
    except urllib.error.HTTPError as e:return e.code,json.load(e)
def expect(name,condition,detail=None):
    evidence.append({'check':name,'passed':bool(condition),'detail':detail})
    if not condition:raise AssertionError(name+': '+str(detail))
def login(username):
    status,body=call('POST','/auth/login',{'username':username,'password':'Labflow123!'})
    expect('login '+username,status==200);return body['token']
try:
    status,meta=call('GET','/meta');expect('API reachable',status==200,meta)
    expect('MySQL backend and reports',meta.get('database')=='mysql' and meta.get('reports')=='mysql')
    expect('unauthenticated access blocked',call('GET','/devices')[0]==401)
    admin,student,manager=login('admin'),login('student'),login('manager')
    expect('student role cannot administer users',call('GET','/users',token=student)[0]==403)
    status,filtered=call('GET','/devices?category=1&size=2&page=1',token=student)
    expect('server filtering and pagination',status==200 and len(filtered['items'])==2 and all(x['category_id']==1 for x in filtered['items']))
    # 生成 2×2 PNG 测试图片（不是用户图片）。
    def chunk(kind,data):return struct.pack('!I',len(data))+kind+data+struct.pack('!I',zlib.crc32(kind+data)&0xffffffff)
    png=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',2,2,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(b'\0'+bytes([80,140,100])*2+b'\0'+bytes([80,140,100])*2))+chunk(b'IEND',b'')
    boundary='LabFlowBoundary123';data=(f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="qa.png"\r\nContent-Type: image/png\r\n\r\n'.encode()+png+f'\r\n--{boundary}--\r\n'.encode())
    req=urllib.request.Request(args.base+'/api/uploads',data=data,headers={'Authorization':'Bearer '+admin,'Content-Type':'multipart/form-data; boundary='+boundary},method='POST')
    with urllib.request.urlopen(req) as r:upload=json.load(r)
    with urllib.request.urlopen(args.base+upload['thumbnailUrl']) as r:expect('image upload and JPEG thumbnail',r.status==200 and r.headers.get_content_type()=='image/jpeg')
    stamp=str(int(time.time()))
    device_input={'code':'QA-'+stamp,'name':'接口验收专用设备','model':'QA-TEST','categoryId':1,'labId':3,'description':'自动测试生成，用于验证权限、并发、归还与维修。','imageId':upload['id'],'tagIds':[1,2]}
    status,device=call('POST','/devices',device_input,admin);expect('device creation',status==200,device.get('id'));did=device['id']
    now=datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).replace(tzinfo=None);start=now+datetime.timedelta(minutes=30);end=start+datetime.timedelta(hours=2)
    booking={'deviceId':did,'startAt':start.isoformat(timespec='seconds'),'endAt':end.isoformat(timespec='seconds'),'purpose':'真实数据库并发审批验收'}
    status,proposal=call('POST','/reservation-proposals',booking,student)
    expect('reservation proposal',status==200)
    confirm_path=f'/reservation-proposals/{proposal["proposalId"]}/confirm'
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        confirmations=list(pool.map(lambda _:call('POST',confirm_path,token=student),range(2)))
    expect('concurrent confirmations create one booking',all(code==200 for code,_ in confirmations)
           and confirmations[0][1]==confirmations[1][1],confirmations)
    rid1=confirmations[0][1]['reservationId']
    status,bookings=call('GET',f'/reservations?deviceId={did}',token=student)
    expect('one booking at the original local time',status==200 and bookings['total']==1
           and bookings['items'][0]['id']==rid1
           and datetime.datetime.fromisoformat(bookings['items'][0]['start_at'])==start.replace(microsecond=0))
    expect('same student cannot submit the same slot twice',call('POST','/reservations',booking,student)[0]==409)
    status,second=call('POST','/reservations',booking,login('student2'))
    expect('different students may request the same pending slot',status==200)
    rid2=second['id']
    expect('manager cannot approve other laboratory',call('POST',f'/reservations/{rid1}/actions',{'action':'approve'},manager)[0]==403)
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        results=list(pool.map(lambda rid:call('POST',f'/reservations/{rid}/actions',{'action':'approve'},admin),[rid1,rid2]))
    expect('concurrent approval: exactly one succeeds',sorted(x[0] for x in results)==[200,409],results)
    winner=rid1 if results[0][0]==200 else rid2
    loser=rid2 if winner==rid1 else rid1
    expect('reject competing request',call('POST',f'/reservations/{loser}/actions',{'action':'reject'},admin)[0]==200)
    expect('student cannot register checkout',call('POST',f'/reservations/{winner}/actions',{'action':'borrow'},student)[0]==403)
    expect('checkout succeeds',call('POST',f'/reservations/{winner}/actions',{'action':'borrow'},admin)[0]==200)
    status,result=call('POST',f'/reservations/{winner}/actions',{'action':'return','condition':'DAMAGED','note':'验收测试：校准异常','checks':[{'name':'功能测试','passed':False}]},admin)
    expect('damaged return completes loan',status==200 and result['status']=='COMPLETED')
    expect('duplicate return rejected',call('POST',f'/reservations/{winner}/actions',{'action':'return','condition':'GOOD'},admin)[0]==409)
    expect('damaged device becomes unavailable',call('GET',f'/devices/{did}',token=admin)[1]['status']=='MAINTENANCE')
    orders=call('GET','/maintenance',token=admin)[1];order=next(x for x in orders if x['device_id']==did)
    expect('repair order created automatically',order['status']=='OPEN')
    expect('repair started',call('POST',f'/maintenance/{order["id"]}/actions',{'action':'start'},admin)[0]==200)
    status,completed=call('POST',f'/maintenance/{order["id"]}/actions',{'action':'complete','note':'完成校准与复测，恢复使用','checks':[{'name':'复测','passed':True}]},admin)
    expect('repair completed',status==200 and completed['status']=='COMPLETED')
    status,report=call('GET','/reports/'+completed['report_id'],token=admin)
    expect('report is immediately available from MySQL',status==200 and report.get('type')=='MAINTENANCE',{'store':meta['reports'],'reportId':completed['report_id']})
    expect('equipment restored',call('GET',f'/devices/{did}',token=admin)[1]['status']=='AVAILABLE')
    scope=login('manager3')
    status,repair=call('POST','/maintenance',{'deviceId':did,'faultType':'校准异常','description':'学生报修测试'},student)
    expect('student submits repair',status==200)
    expect('manager sees scoped repair',any(m['id']==repair['id'] for m in call('GET','/maintenance',token=scope)[1]))
    repair_path=f'/maintenance/{repair["id"]}/actions'
    expect('unrelated lab cannot process repair',call('POST',repair_path,{'action':'start'},manager)[0]==403)
    expect('assigned lab accepts repair',call('POST',repair_path,{'action':'start'},scope)[0]==200)
    expect('assigned lab closes repair',call('POST',repair_path,{'action':'complete','note':'校准完成'},scope)[0]==200)
    status,other=call('POST','/reservations',booking,student)
    path=f'/reservations/{other["id"]}/actions'
    expect('assigned manager approves',call('POST',path,{'action':'approve'},scope)[0]==200)
    expect('approval visible to borrower',any(r['id']==other['id'] and r['status']=='APPROVED' for r in call('GET','/dashboard',token=student)[1]['updates']))
    expect('assigned manager checks out',call('POST',path,{'action':'borrow'},scope)[0]==200)
    expect('adjust return time',call('POST',path.replace('/actions','/due'),{'dueAt':(end+datetime.timedelta(hours=1)).isoformat(timespec='seconds')},student)[0]==200)
    expect('owner self return',call('POST',path,{'action':'return','condition':'GOOD'},student)[0]==200)
    month_path='/stats/month?month='+now.strftime('%Y-%m')
    expect('monthly details scoped',sum(r['code']==device_input['code'] for r in call('GET',month_path,token=scope)[1])==2
           and not any(r['code']==device_input['code'] for r in call('GET',month_path,token=manager)[1]))
    stats=call('GET','/stats',token=admin)[1]
    expect('cross analysis available',isinstance(stats['monthly'],list) and len(stats['monthly'])>0)
    if args.require_large_data:expect('each shard >= 100000 rows',all(s['count']>=100000 for s in stats['shards']),stats['shards'])
    output={'testedAt':datetime.datetime.now().isoformat(),'environment':meta,'shards':stats['shards'],'checks':evidence}
    Path(args.output).parent.mkdir(parents=True,exist_ok=True);Path(args.output).write_text(json.dumps(output,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps({'passed':len(evidence),'failed':0,'environment':meta,'shards':stats['shards']},ensure_ascii=False))
except Exception:
    Path(args.output).parent.mkdir(parents=True,exist_ok=True);Path(args.output).write_text(json.dumps({'checks':evidence},ensure_ascii=False,indent=2),encoding='utf8');raise
