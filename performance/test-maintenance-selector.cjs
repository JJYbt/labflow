// Regression test of actual frontend modules using simulated API and modal. No database writes.
// Run: node --experimental-vm-modules performance/test-maintenance-selector.cjs
const vm=require('node:vm'), fs=require('node:fs'), path=require('node:path'), assert=require('node:assert/strict');
const root=path.resolve(__dirname,'..'), ctx=vm.createContext({sessionStorage:{getItem:()=>''}});
let rows=Array.from({length:31},(_,i)=>({id:i+1,name:'Device '+(i+1),code:'T'+(i+1),status:'AVAILABLE',lab_id:i===30||i<24?1:2})).concat([{id:32,name:'Borrowed',code:'B',status:'BORROWED',lab_id:1},{id:33,name:'Maintenance',code:'M',status:'MAINTENANCE',lab_id:1}]);
let calls=[], modal, toast;
const mocks={
 'services/api.js':{api:async(url,opt)=>{calls.push([url,opt]); if(opt)return {id:99};const q=new URL(url,'http://localhost').searchParams;let r=rows.filter(d=>!q.has('status')||d.status===q.get('status'));let page=Number(q.get('page')),size=Number(q.get('size'));return {items:r.slice(page*size,(page+1)*size),total:r.length}}},
 'components/dialog.js':{formModal:(...args)=>modal=args},
 'components/toast.js':{toast:(...args)=>toast=args}
};
const cache=new Map();
function mod(file){if(cache.has(file))return cache.get(file); let key=path.relative(path.join(root,'frontend/src'),file).split(path.sep).join('/'), m;
 if(mocks[key]){let obj=mocks[key];m=new vm.SyntheticModule(Object.keys(obj),function(){for(const [k,v] of Object.entries(obj))this.setExport(k,v)},{context:ctx,identifier:file});}
 else m=new vm.SourceTextModule(fs.readFileSync(file,'utf8'),{context:ctx,identifier:file});
 cache.set(file,m);return m;}
(async()=>{const entry=mod(path.join(root,'frontend/src/pages/maintenance/components/create-order-dialog.js'));await entry.link((name,parent)=>mod(path.resolve(path.dirname(parent.identifier),name)));await entry.evaluate();const state=cache.get(path.join(root,'frontend/src/state.js')).namespace.state;
for(const [role,lab,expected,filtered] of [['ADMIN',null,31,true],['MANAGER',1,25,true],['MANAGER',2,6,true],['STUDENT',null,32,false]]){
 calls=[];modal=null;state.user={roles:[role],labId:lab};await entry.namespace.addMaintenance(()=>{});
 const ids=[...modal[2].matchAll(/<option value="(\d+)"/g)].map(m=>Number(m[1]));
 assert.equal(ids.length,expected);assert.equal(ids.includes(33),false);assert.equal(ids.includes(32),!filtered);assert.equal(ids.includes(31),role!=='MANAGER'||lab===1);
 assert.equal(calls.length,2);assert.ok(calls.every(([u])=>u.includes('status=AVAILABLE')===filtered));
 if(ids.includes(31)){await modal[4](new Map([['deviceId','31'],['faultType','test'],['description','test']]));assert.equal(calls.at(-1)[0],'/maintenance');assert.equal(calls.at(-1)[1].body.deviceId,31);}
 console.log('PASS',role,lab,ids.length,'options, 2 pages');
}
state.user={roles:['ADMIN']}; rows=[];calls=[];modal=null;toast=null;await entry.namespace.addMaintenance(()=>{});assert.equal(modal,null);assert.equal(toast[1],true); console.log('PASS no available devices');
})().catch(err=>{console.error(err);process.exitCode=1});
