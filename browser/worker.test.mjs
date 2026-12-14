import {test} from "node:test";
import assert from "node:assert/strict";
import {BLOCK_ALARM} from "./blocker.mjs";

const area=()=>{
  const data={};
  return {data,get:async key=>({[key]:structuredClone(data[key])}),set:async changes=>Object.assign(data,structuredClone(changes)),remove:async key=>delete data[key]};
};
let fixtureId=0;
async function fixture(t){
  const actual={chrome:globalThis.chrome,fetch:globalThis.fetch,now:Date.now};
  let time=Date.UTC(2026,10,30,10), focus={ok:true,active:true,paused:false,phase:"focus",remainingMs:70_000};
  let idle="active", windows=[{id:1,type:"normal",focused:true}];
  let tabs=[{id:2,windowId:1,active:true,status:"complete",url:"https://study.example/secret?needle=secret"}];
  let historyCalls=0, activityOffline=false;
  const permissions=new Set(),origins=new Set(),rules=new Map(),alarms=new Map(),network=[],covers=[];
  const listenerLists=[];
  const signal=()=>{
    const listeners=[];
    listenerLists.push(listeners);
    return {addListener:fn=>listeners.push(fn),emit:(...args)=>listeners.map(fn=>fn(...args))};
  };
  const windowsApi={getAll:async()=>windows,onFocusChanged:signal()};
  const tabApi={onActivated:signal(),onUpdated:signal(),get:async id=>tabs.find(t=>t.id===id),
    query:async filter=>tabs.filter(t=>(!filter.active||t.active)&&(filter.windowId===undefined||t.windowId===filter.windowId)),
    update:async(id,what)=>covers.push([id,what])};
  const permissionApi={onRemoved:signal(),contains:async q=>(q.permissions??[]).every(p=>permissions.has(p))&&(q.origins??[]).every(o=>origins.has(o)),
    remove:async q=>{
      const removed={permissions:(q.permissions??[]).filter(p=>permissions.delete(p)),origins:(q.origins??[]).filter(o=>origins.delete(o))};
      if(removed.permissions.length||removed.origins.length)permissionApi.onRemoved.emit(removed);
      return true;
    }};
  const api={storage:{local:area(),session:area()},permissions:permissionApi,windows:windowsApi,tabs:tabApi,
    idle:{onStateChanged:signal(),queryState:async()=>idle,setDetectionInterval:()=>{}},
    runtime:{id:"fixture",getURL:page=>"chrome-extension://fixture/"+page,onInstalled:signal(),onStartup:signal(),onMessage:signal()},
    alarms:{onAlarm:signal(),create:async(n,when)=>alarms.set(n,when),clear:async n=>alarms.delete(n)},
    history:{search:async()=>{historyCalls++;return [{url:"https://social.example/private?secret=1"}];},
      getVisits:async()=>[{visitTime:time-200,visitId:"41",isLocal:true}]},
    declarativeNetRequest:{getSessionRules:async()=>[...rules.values()],updateSessionRules:async({removeRuleIds=[],addRules=[]})=>{
      for(const id of removeRuleIds)rules.delete(id);for(const rule of addRules)rules.set(rule.id,rule);
    }}};
  globalThis.chrome=api;Date.now=()=>time;
  globalThis.fetch=async(url,init)=>{
    network.push({url,init});
    if(url.endsWith("/focus")){
      if(focus===null)throw new Error("Offline");
      return {ok:true,json:async()=>focus};
    }
    if(activityOffline)throw new Error("Activity acknowledgment unavailable");
    return {ok:true,json:async()=>({ok:true,ack:JSON.parse(init.body).map(e=>e.eventId)})};
  };
  t.after(()=>{globalThis.chrome=actual.chrome;globalThis.fetch=actual.fetch;Date.now=actual.now;});
  const loadWorker=()=>import("./worker.js?fixture="+(++fixtureId));
  await loadWorker();
  const message=(type,extra={},page="options.html")=>new Promise((resolve,reject)=>{
    const sent=api.runtime.onMessage.emit({type,...extra},{id:"fixture",url:api.runtime.getURL(page)},resolve);
    if(!sent.includes(true))reject(new Error("Denied sender"));
  });
  const tick=async(name="pulse")=>{api.alarms.onAlarm.emit({name});await message("status");};
  const restart=async()=>{
    for(const listeners of listenerLists)listeners.length=0;
    api.storage.session=area();
    alarms.clear();rules.clear();
    await loadWorker();
    api.runtime.onStartup.emit();
    return message("status");
  };
  return {api,time:()=>time,advance:ms=>time+=ms,tick,message,restart,rules,alarms,network,covers,permissions,origins,
    set:delta=>{if("windows" in delta)windows=delta.windows;if("tabs" in delta)tabs=delta.tabs;
      if("activityOffline" in delta)activityOffline=delta.activityOffline;
      if("idle" in delta)idle=delta.idle;if("focus" in delta)focus=delta.focus;},
    historyCalls:()=>historyCalls};
}

test("local ledger is independent of pairing; two tabs same hostname; suspend, lock and revoke never manufacture time",async t=>{
  const f=await fixture(t);
  assert.equal((await f.message("insights")).enabled,false);
  await f.tick();
  assert.equal(f.historyCalls(),0);
  assert.equal((await f.message("local-settings",{enabled:true,excluded:[]})).ok,false);
  f.permissions.add("tabs");
  assert.equal((await f.message("local-settings",{enabled:true,excluded:[]})).ok,true);
  f.advance(9_000);
  f.set({tabs:[{id:3,windowId:1,active:true,status:"complete",url:"https://study.example/new"}]});
  f.api.tabs.onActivated.emit({tabId:3});await f.message("status");
  f.advance(30_000);await f.tick();
  let s=await f.message("insights");
  assert.deepEqual(s.intervals.map(x=>[x.host,x.tab.split(":").at(-1),x.to-x.from]),[["study.example","2",9000],["study.example","3",30000]]);
  assert.doesNotMatch(JSON.stringify(s),/needle|\/new|https:/);
  f.advance(300_000);await f.tick();
  f.set({idle:"locked"});f.advance(2000);f.api.idle.onStateChanged.emit("locked");await f.tick();
  await f.api.permissions.remove({permissions:["tabs"]});await f.tick();
  s=await f.message("insights");assert.equal(s.intervals.length,2);assert.equal(s.hasTabs,false);
  assert.equal(f.network.length,0);
});

test("history import reads only on an authorized gesture path, revokes grant, keeps visits separate, and explicit erase wins",async t=>{
  const f=await fixture(t);
  assert.equal((await f.message("import-history",{days:7})).ok,false);assert.equal(f.historyCalls(),0);
  f.permissions.add("history");
  assert.equal((await f.message("import-history",{days:7})).found,1);
  assert.equal(f.permissions.has("history"),false);
  let s=await f.message("insights");
  assert.equal(s.visits.length,1);assert.deepEqual(s.intervals,[]);
  assert.doesNotMatch(JSON.stringify(s),/secret|private|https:/);
  f.permissions.add("history");await f.message("import-history",{days:1});
  s=await f.message("insights");assert.equal(s.visits.length,1);
  await f.message("erase-local");assert.deepEqual((await f.message("insights")).visits,[]);
  await assert.rejects(f.message("insights",{},"protected.html"),/Denied/);
  assert.equal(f.network.length,0);
});

test("Lock-In requests only on explicit activation; expiry, break, outage, user stop, and startup clear rules",async t=>{
  const f=await fixture(t);
  const server="https://track.example",domain="social.example";
  for(const origin of [server+"/*","https://*."+domain+"/*","http://*."+domain+"/*"])f.origins.add(origin);
  const token="trk_"+"a".repeat(43);
  assert.equal((await f.message("pair",{server,token})).enabled,false);
  f.set({tabs:[{id:8,windowId:1,active:true,status:"complete",url:"https://social.example/private"}]});
  let s=await f.message("start-auto",{domains:[domain],coverExisting:true});
  assert.equal(s.autoFocus,true);assert.equal(f.rules.size,1);assert.equal(f.covers.length,1);
  assert.ok(f.alarms.get(BLOCK_ALARM).when>f.time());assert.ok(!JSON.stringify(f.covers).includes("private"));
  f.set({focus:{ok:true,active:true,paused:false,phase:"break",remainingMs:100_000}});await f.tick();
  assert.equal(f.rules.size,0);
  f.set({focus:{ok:true,active:true,paused:false,phase:"focus",remainingMs:40_000}});await f.tick();
  assert.equal(f.rules.size,1);
  f.set({focus:null});await f.tick();assert.equal(f.rules.size,0);
  f.set({focus:{ok:true,active:true,paused:false,phase:"focus",remainingMs:40_000}});await f.tick();
  f.advance(42_000);await f.tick(BLOCK_ALARM);assert.equal(f.rules.size,0);
  await f.message("stop-block");s=await f.message("status");assert.equal(s.autoFocus,false);
  f.rules.set(7006,{id:7006});f.api.runtime.onStartup.emit();await f.message("status");assert.equal(f.rules.size,0);
  for(const origin of ["https://*."+domain+"/*","http://*."+domain+"/*"])f.origins.add(origin);
  assert.equal((await f.message("start-auto",{domains:[domain]})).autoFocus,true);
  const polls=f.network.length;
  assert.equal((await f.restart()).autoFocus,false);
  await f.tick();assert.equal(f.network.length,polls);assert.equal(f.rules.size,0);
  assert.equal(f.network.every(x=>x.url.endsWith("/focus")),true);
});

test("optional sync sends exact coarse keys only; disconnect preserves local ledger and shared tab grant",async t=>{
  const f=await fixture(t);
  f.permissions.add("tabs");
  f.origins.add("https://track.example/*");
  await f.message("local-settings",{enabled:true,excluded:[]});
  await f.message("pair",{server:"https://track.example",token:"trk_"+"a".repeat(43),sync:true});
  f.advance(30_000);await f.tick();
  assert.equal(f.network.length,1);
  const payload=JSON.parse(f.network[0].init.body);
  assert.deepEqual(Object.keys(payload[0]),["eventId","source","startMs","endMs"]);
  const before=await f.message("insights");assert.equal(before.intervals.length,1);
  await f.message("disconnect");
  const after=await f.message("insights");
  assert.equal(after.hasTabs,true);assert.deepEqual(after.intervals,before.intervals);
  assert.equal((await f.message("status")).server,"");
});

test("duplicate pulses and offline restart preserve one browser event for replay",async t=>{
  const f=await fixture(t);
  const server="https://track.example";
  const from=f.time();
  f.permissions.add("tabs");
  f.origins.add(server+"/*");
  await f.message("local-settings",{enabled:true,excluded:[]});
  await f.message("pair",{server,token:"trk_"+"a".repeat(43),sync:true});
  f.set({activityOffline:true});
  f.advance(30_000);
  await f.tick();await f.tick();
  assert.equal(f.network.length,1);
  const first=f.network[0].init.body;
  const events=JSON.parse(first);
  assert.equal(events.length,1);
  assert.deepEqual(events[0],{eventId:events[0].eventId,source:"browser",startMs:from,endMs:from+30_000});
  assert.match(events[0].eventId,/^[\da-f-]{36}$/);
  const before=await f.message("insights");
  assert.deepEqual(before.intervals.map(r=>[r.host,r.from,r.to]),[["study.example",from,from+30_000]]);

  f.advance(15_000);
  const restarted=await f.restart();
  assert.equal(restarted.queued,1);
  assert.equal(restarted.error,"Activity acknowledgment unavailable");
  assert.deepEqual((await f.message("insights")).intervals,before.intervals);
  assert.equal(f.network.length,1);

  f.advance(15_000);
  f.set({activityOffline:false});
  await f.tick();await f.tick();
  assert.deepEqual(f.network.map(request=>request.init.body),[first,first]);
  assert.equal((await f.message("status")).queued,0);
  assert.deepEqual((await f.message("insights")).intervals,before.intervals);
});

test("revoking the Track origin releases automatic focus protection",async t=>{
  const f=await fixture(t);
  const server="https://track.example",domain="social.example";
  const serverGrant={origins:[server+"/*"]};
  for(const origin of [...serverGrant.origins,"https://*."+domain+"/*","http://*."+domain+"/*"])f.origins.add(origin);
  await f.message("pair",{server,token:"trk_"+"a".repeat(43)});
  assert.equal((await f.message("start-auto",{domains:[domain]})).autoFocus,true);
  assert.equal(f.rules.size,1);
  await f.api.permissions.remove(serverGrant);
  assert.equal((await f.message("status")).autoFocus,false);
  assert.equal(f.rules.size,0);
  assert.equal(f.alarms.has(BLOCK_ALARM),false);
  await f.tick();
  for(const origin of ["https://*."+domain+"/*","http://*."+domain+"/*"])f.origins.add(origin);
  assert.equal((await f.message("start-auto",{domains:[domain]})).ok,false);
  assert.equal(f.network.length,1);
});
