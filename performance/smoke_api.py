"""使用标准库验证真实 HTTP 接口；会新增独立的 QA 设备与业务记录。"""
import argparse,base64,concurrent.futures,datetime,json,struct,time,urllib.request,urllib.error,zlib
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--base',default='http://127.0.0.1:8080');p.add_argument('--require-large-data',action='store_true');p.add_argument('--output',default='performance/results/api-smoke.json');args=p.parse_args()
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
    now=datetime.datetime.now();start=now+datetime.timedelta(minutes=30);end=start+datetime.timedelta(hours=2)
    booking={'deviceId':did,'startAt':start.isoformat(timespec='seconds'),'endAt':end.isoformat(timespec='seconds'),'purpose':'真实数据库并发审批验收'}
    status,first=call('POST','/reservations',booking,student);expect('booking creation',status==200);rid1=first['id']
    status,second=call('POST','/reservations',booking,student);rid2=second['id'];expect('pending requests may overlap',status==200)
    expect('manager cannot approve other laboratory',call('POST',f'/reservations/{rid1}/actions',{'action':'approve'},manager)[0]==403)
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        results=list(pool.map(lambda rid:call('POST',f'/reservations/{rid}/actions',{'action':'approve'},admin),[rid1,rid2]))
    expect('concurrent approval: exactly one succeeds',sorted(x[0] for x in results)==[200,409],results)
    winner=rid1 if results[0][0]==200 else rid2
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
    for attempt in range(25):
        status,report=call('GET','/reports/'+completed['report_id'],token=admin)
        if status==200:break
        time.sleep(1)
    expect('report delivered and read from configured store',status==200 and report.get('type')=='MAINTENANCE',{'store':meta['reports'],'reportId':completed['report_id']})
    expect('equipment restored',call('GET',f'/devices/{did}',token=admin)[1]['status']=='AVAILABLE')
    stats=call('GET','/stats',token=admin)[1]
    expect('cross analysis available',isinstance(stats['monthly'],list) and len(stats['monthly'])>0)
    if args.require_large_data:expect('each shard >= 100000 rows',all(s['count']>=100000 for s in stats['shards']),stats['shards'])
    output={'testedAt':datetime.datetime.now().isoformat(),'environment':meta,'shards':stats['shards'],'checks':evidence}
    Path(args.output).parent.mkdir(parents=True,exist_ok=True);Path(args.output).write_text(json.dumps(output,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps({'passed':len(evidence),'failed':0,'environment':meta,'shards':stats['shards']},ensure_ascii=False))
except Exception:
    Path(args.output).parent.mkdir(parents=True,exist_ok=True);Path(args.output).write_text(json.dumps({'checks':evidence},ensure_ascii=False,indent=2),encoding='utf8');raise
