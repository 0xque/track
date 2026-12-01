import {focusLease} from "./focus-policy.mjs";
import {blockConfig,isBlockRule,BLOCK_ALARM} from "./blocker.mjs";
import {classifyUrl,validateRules} from "./rules.mjs";
import {appendInterval,cleanInsights,EMPTY_INSIGHTS,foregroundSample,mergeVisits,normalizeExclusions,observeTab} from "./foreground.mjs";
import {readVisits} from "./history-import.mjs";
import {coverMatchingTabs} from "./tab-protection.mjs";
import {sampleInterval,appendQueue,pruneQueue,acceptAck,backoffMs} from "./tracker.mjs";
const api=globalThis.browser??globalThis.chrome;
const KEY="pulseState",LOCAL="pulseLocalInsights",SESSION="pulseSessionScope",ANCHOR="pulseForegroundAnchor";
let coverRevision=0,observationRevision=0;
const TAB_GRANT={permissions:["tabs"]},HISTORY_GRANT={permissions:["history"]};
async function insights(now=Date.now()){
  const old=(await api.storage.local.get(LOCAL))[LOCAL];
  return cleanInsights(old,now);
}
async function saveInsights(s){await api.storage.local.set({[LOCAL]:s});}
async function tabScope(){
  const old=(await api.storage.session.get(SESSION))[SESSION];
  if(old)return old;
  const id=crypto.randomUUID().slice(0,12);
  await api.storage.session.set({[SESSION]:id});
  return id;
}
async function resetAnchor(){await api.storage.session.remove(ANCHOR);}
async function releaseTabs(){
  const [s,local]=await Promise.all([load(),insights()]);
  if(!s.domainRulesEnabled&&!local.enabled)await api.permissions.remove(TAB_GRANT);
}
let serial=Promise.resolve();
function run(fn){const next=serial.then(fn,fn);serial=next.catch(()=>{});return next;}
const empty=()=>({enabled:false,server:"",token:"",last:null,queue:[],dropped:0,failures:0,nextSyncMs:0,error:"",domainRulesEnabled:false,rules:[],excluded:[],blockUntil:0,blockDomains:[],autoFocus:false,autoDomains:[],autoStatus:"",coverExisting:false});
async function load(){const old=(await api.storage.local.get(KEY))[KEY];return old?{...empty(),...old,last:typeof old.last==="number"?null:old.last}:empty();}
async function save(s){await api.storage.local.set({[KEY]:s});}
async function sample({transition=false,certainEnd=false,at=Date.now(),rev=observationRevision}={}){
  const [s,local]=await Promise.all([load(),insights(at)]);
  if(!s.enabled&&!local.enabled){await resetAnchor();return;}
  let coarse=null, personal=null;
  // A pending event after slow network work is not evidence about what was visible at its timestamp.
  const timely=()=>Date.now()-at<=2500&&rev===observationRevision;
  if(timely())try{
    const [windows,idle]=await Promise.all([api.windows.getAll({windowTypes:["normal"]}),api.idle.queryState(60)]);
    const focused=windows.find(w=>w.focused&&!w.incognito);
    if(focused&&idle==="active"){
      if(s.enabled&&!s.domainRulesEnabled)coarse={};
      if((local.enabled||s.domainRulesEnabled)&&await api.permissions.contains(TAB_GRANT)){
        const [tab]=await api.tabs.query({active:true,windowId:focused.id});
        if(s.enabled&&s.domainRulesEnabled&&tab?.url&&!tab.incognito)coarse=classifyUrl(tab.url,s.rules,s.excluded);
        if(local.enabled)personal=observeTab(tab,focused,await tabScope(),local.excluded);
      }
    }
  }catch{/* Unknown state is never counted. */}
  if(!timely()){coarse=null;personal=null;}
  if(s.enabled){
    const next=sampleInterval(s.last,at,coarse,()=>crypto.randomUUID());
    Object.assign(s,appendQueue(s.queue,next.event,s.dropped),{last:next.last});
    await save(s);
  }
  if(!local.enabled)return;
  const previous=(await api.storage.session.get(ANCHOR))[ANCHOR];
  const next=foregroundSample(previous,timely()?personal:null,at,{transition,certainEnd:certainEnd&&Date.now()-at<=2500});
  if(next.next)await api.storage.session.set({[ANCHOR]:next.next});else await resetAnchor();
  if(next.row||!transition){
    local.intervals=appendInterval(local.intervals,next.row);
    await saveInsights(cleanInsights(local,at));
  }
}
async function flush(force=false){
  const s=await load(),now=Date.now();
  if(!s.enabled||!s.server||!s.token||!s.queue.length||(!force&&s.nextSyncMs>now))return;
  Object.assign(s,pruneQueue(s.queue,now,s.dropped));await save(s);
  const batch=s.queue.slice(0,200).map(({eventId,source,startMs,endMs,category})=>
    ({eventId,source,startMs,endMs,...(category?{category}:{})}));if(!batch.length)return;
  try{
    const response=await fetch(s.server+"/api/integrations/activity",{method:"POST",headers:{"content-type":"application/json",authorization:"Bearer "+s.token},body:JSON.stringify(batch),redirect:"error",credentials:"omit",signal:AbortSignal.timeout(10000)});
    if(!response.ok)throw new Error(response.status===401||response.status===403?"Token rejected; check Track Settings":"Server returned "+response.status);
    const result=await response.json();
    if(!result.ok)throw new Error("Invalid acknowledgment");
    s.queue=acceptAck(s.queue,batch,result.ack);s.error="";s.failures=0;s.nextSyncMs=0;s.lastSync=Date.now();
  }catch(e){s.error=e instanceof Error?e.message:"Sync unavailable";s.failures++;s.nextSyncMs=Date.now()+backoffMs(s.failures);}
  await save(s);
}
async function clearBlock(s,keepOrigins=false){
  coverRevision++;
  const rules=await api.declarativeNetRequest.getSessionRules();
  await api.declarativeNetRequest.updateSessionRules({removeRuleIds:rules.filter(r=>isBlockRule(r.id)).map(r=>r.id)});
  await api.alarms.clear(BLOCK_ALARM);
  if(!keepOrigins&&s.blockDomains.length){const origins=blockConfig(s.blockDomains,1,"").origins;await api.permissions.remove({origins});}
  s.blockUntil=0;s.blockDomains=[];
  if(s.autoStatus==="Following focus phase")s.autoStatus="Waiting for a fresh focus check";
  if(!keepOrigins)s.coverExisting=false;
  await save(s);
}
async function cover(s,id){
  if(!s.coverExisting||s.blockUntil<=Date.now())return;
  const rev=coverRevision;
  await coverMatchingTabs(api,s.blockDomains,()=>rev===coverRevision&&s.blockUntil>Date.now(),id);
}
async function startBlock(s,domains,minutes,coverExisting){
  if(s.autoFocus)throw new Error("Disable automatic focus blocking first.");
  const c=blockConfig(domains,minutes,s.server);
  if(!await api.permissions.contains({origins:c.origins}))throw new Error("Site permissions required.");
  if(s.blockUntil)throw new Error("Stop the existing block first.");
  s.coverExisting=coverExisting===true;s.blockUntil=Date.now()+c.minutes*60000;s.blockDomains=c.domains;await save(s);
  try{await api.alarms.create(BLOCK_ALARM,{when:s.blockUntil});await api.declarativeNetRequest.updateSessionRules({addRules:c.rules});await cover(s);}catch(e){await clearBlock(s);throw e;}
}
async function stopAuto(s){
  const domains=s.autoDomains;
  s.autoFocus=false;s.autoDomains=[];s.autoStatus="";s.coverExisting=false;
  await clearBlock(s,true);
  if(domains.length)await api.permissions.remove({origins:blockConfig(domains,1,"").origins});
  await save(s);
}
function autoBlockConfig(s,domains=s.autoDomains){
  const config=blockConfig(domains,1,s.server);
  return {...config,origins:[...config.origins,s.server+"/*"]};
}
async function followFocus(s){
  if(!s.autoFocus)return;
  let expiry=0,status="Not in a focus phase";
  try{
    const config=autoBlockConfig(s);
    if(!await api.permissions.contains({origins:config.origins}))throw new Error("Site permissions revoked");
    const start=Date.now(),rev=coverRevision;
    const response=await fetch(s.server+"/api/integrations/focus",{headers:{authorization:"Bearer "+s.token},redirect:"error",credentials:"omit",cache:"no-store",signal:AbortSignal.timeout(5000)});
    if(!response.ok)throw new Error(response.status===403?"Token needs focus:read scope":"Focus status unavailable");
    const result=await response.json(),now=Date.now();
    expiry=rev===coverRevision?focusLease(result,now,Math.max(0,now-start)):0;
    if(expiry){
      const needsCover=s.blockUntil<=now;
      const rules=await api.declarativeNetRequest.getSessionRules();
      await api.alarms.create(BLOCK_ALARM,{when:expiry});
      await api.declarativeNetRequest.updateSessionRules({removeRuleIds:rules.filter(r=>isBlockRule(r.id)).map(r=>r.id),addRules:config.rules});
      s.blockUntil=expiry;s.blockDomains=config.domains;s.autoStatus="Following focus phase";
      await save(s);if(needsCover)await cover(s);return;
    }
  }catch(e){status=e instanceof Error?e.message:"Focus status unavailable";}
  s.autoStatus=status;await clearBlock(s,true);
}
async function startAuto(s,domains,coverExisting){
  if(s.blockUntil||s.autoFocus)throw new Error("Stop the current block first.");
  const config=autoBlockConfig(s,domains);
  if(!s.token||!await api.permissions.contains({origins:config.origins}))throw new Error("Pair and grant site permissions first.");
  s.coverExisting=coverExisting===true;s.autoFocus=true;s.autoDomains=config.domains;s.autoStatus="Connecting";await save(s);await followFocus(s);
}
async function tick(force=false){
  const s=await load();
  if(s.blockUntil&&s.blockUntil<=Date.now())await clearBlock(s,s.autoFocus);
  await sample();
  if(s.autoFocus)await followFocus(await load());
  await flush(force);
}
async function resetSample(){
  const s=await load();s.last=null;await resetAnchor();
  await api.permissions.remove(HISTORY_GRANT);
  if(s.autoFocus)await stopAuto(s);else await clearBlock(s);
  await saveInsights(await insights());
  await api.idle.setDetectionInterval(60);
  await api.alarms.create("pulse",{periodInMinutes:0.5});
}
function enqueue(fn){void run(fn).catch(()=>{});}
function transition(tabId,checkCover=false,certainEnd=false){
  const at=Date.now(),rev=++observationRevision;
  enqueue(async()=>{
    const s=await load();
    if(s.blockUntil&&s.blockUntil<=Date.now())await clearBlock(s,s.autoFocus);
    if(checkCover)await cover(s,tabId);
    await sample({transition:true,at,rev,certainEnd});
  });
}
api.alarms.onAlarm.addListener(a=>{
  if(a.name==="pulse")enqueue(()=>tick());
  else if(a.name===BLOCK_ALARM)enqueue(async()=>{const s=await load();if(s.blockUntil<=Date.now())await clearBlock(s,s.autoFocus);});
});
api.windows.onFocusChanged.addListener(()=>transition(undefined,false,true));
api.tabs.onActivated.addListener(({tabId})=>transition(tabId,true,true));
api.tabs.onUpdated.addListener((tabId,change,tab)=>{
  if(tab?.active===true&&(change.url||change.status==="loading"||change.status==="complete"))transition(tabId,change.status==="complete",Boolean(change.url)||change.status==="loading");
});
api.idle.onStateChanged.addListener(()=>transition());
api.permissions.onRemoved.addListener(removed=>{
  if(removed.permissions?.includes("tabs"))observationRevision++;
  if(removed.origins?.length)coverRevision++;
  enqueue(async()=>{
    const s=await load();
    if(removed.permissions?.includes("tabs")){await resetAnchor();s.last=null;await save(s);}
    const domains=s.autoFocus?s.autoDomains:s.blockDomains;
    if(domains.length){
      const {origins}=s.autoFocus?autoBlockConfig(s):blockConfig(domains,1,s.server);
      if(!await api.permissions.contains({origins})){
        if(s.autoFocus)await stopAuto(s);else await clearBlock(s);
      }
    }
  });
});
api.runtime.onInstalled.addListener(()=>enqueue(resetSample));
api.runtime.onStartup.addListener(()=>enqueue(resetSample));
api.runtime.onMessage.addListener((m,sender,reply)=>{
  if(sender.id!==api.runtime.id||!["popup.html","options.html"].some(page=>sender.url===api.runtime.getURL(page)))return false;
  if(m?.type==="stop-block"||m?.type==="disconnect")coverRevision++;
  void run(async()=>{
    const s=await load();
    if(m?.type==="insights"){
      const local=await insights();await saveInsights(local);
      return reply({ok:true,...local,hasTabs:await api.permissions.contains(TAB_GRANT)});
    }else if(m?.type==="local-settings"){
      if(m.enabled===true&&!await api.permissions.contains(TAB_GRANT))throw new Error("Tab permission is required.");
      const local=await insights();
      local.enabled=m.enabled===true;local.excluded=normalizeExclusions(m.excluded);
      await resetAnchor();await saveInsights(cleanInsights(local,Date.now()));
      if(!local.enabled)await releaseTabs();else await sample({transition:true});
      return reply({ok:true});
    }else if(m?.type==="erase-local"){
      const local=await insights();await resetAnchor();
      await saveInsights({...EMPTY_INSIGHTS(),enabled:local.enabled,excluded:local.excluded});
      return reply({ok:true});
    }else if(m?.type==="import-history"){
      const now=Date.now();
      if(!await api.permissions.contains(HISTORY_GRANT))throw new Error("History permission is required.");
      try{
        const local=await insights(now);
        const result=await readVisits(api.history,{days:m.days,now,excluded:local.excluded});
        if(!await api.permissions.contains(HISTORY_GRANT))throw new Error("History permission was removed.");
        local.visits=mergeVisits(local.visits,result.items);
        await saveInsights(cleanInsights(local,Date.now()));
        return reply({ok:true,found:result.items.length,truncated:result.truncated});
      }finally{await api.permissions.remove(HISTORY_GRANT);}
    }else if(m?.type==="pair"){
      const url=new URL(m.server);
      if(url.protocol!=="https:"||url.username||url.password||url.search||url.hash||url.pathname!=="/"||!/^trk_[A-Za-z0-9_-]{43}$/.test(m.token))throw new Error("Use an HTTPS server origin and a scoped Track integration token.");
      if(!await api.permissions.contains({origins:[url.origin+"/*"]}))throw new Error("Server permission required.");
      if(s.server)throw new Error("Disconnect the existing collector before pairing again.");
      if(s.blockUntil)await clearBlock(s);
      await save({...empty(),enabled:m.sync===true,server:url.origin,token:m.token});await resetSample();await tick(true);
    }else if(m.type==="pause"){s.enabled=false;s.last=null;await save(s);}
    else if(m.type==="resume"){if(!s.token)throw new Error("Pair first.");s.enabled=true;s.last=null;await save(s);await tick(true);}
    else if(m.type==="disconnect"){if(s.autoFocus)await stopAuto(s);else await clearBlock(s);await save(empty());if(s.server)await api.permissions.remove({origins:[s.server+"/*"]});await releaseTabs();}
    else if(m.type==="start-block"){await startBlock(s,m.domains,m.minutes,m.coverExisting);}
    else if(m.type==="start-auto"){await startAuto(s,m.domains,m.coverExisting);}
    else if(m.type==="stop-block"){if(s.autoFocus)await stopAuto(s);else await clearBlock(s); }
    else if(m.type==="rules"){
      if(!s.token)throw new Error("Pair first.");
      if(m.enabled===true){
        if(!await api.permissions.contains({permissions:["tabs"]}))throw new Error("Tab permission is required for local rules.");
        Object.assign(s,validateRules(m.rules,m.excluded),{domainRulesEnabled:true,last:null});
      }else{Object.assign(s,{domainRulesEnabled:false,rules:[],excluded:[],last:null});}
      await save(s);if(!s.domainRulesEnabled)await releaseTabs();
    }
    else if(m.type==="sync")await tick(true);
    else if(m.type!=="status")throw new Error("Unknown command");
    const next=await load(),local=await insights();reply({ok:true,localEnabled:local.enabled,hasTabs:await api.permissions.contains(TAB_GRANT),enabled:next.enabled,server:next.server,queued:next.queue.length,dropped:next.dropped,lastSync:next.lastSync,error:next.error,domainRulesEnabled:next.domainRulesEnabled,rules:next.rules,excluded:next.excluded,blockUntil:next.blockUntil,blockDomains:next.blockDomains,autoFocus:next.autoFocus,autoStatus:next.autoStatus});
  }).catch(e=>reply({ok:false,error:e instanceof Error?e.message:"Request failed"}));return true;
});
