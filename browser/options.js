import {DAY_MS,summarizeInsights} from "./foreground.mjs";

const api=globalThis.browser??globalThis.chrome;
const $=id=>document.getElementById(id);
const H={permissions:["history"]};
let state,period="today",mode="sites",refreshing=false;
const notify=text=>{$("notice").textContent=text;};
const call=async(type,extra={})=>{
  const r=await api.runtime.sendMessage({type,...extra});
  if(!r?.ok)throw new Error(r?.error||"Pulse is unavailable.");
  return r;
};
function duration(ms){
  const seconds=Math.floor(ms/1000);
  if(!seconds)return ms?"<1 s":"0 s";
  const h=Math.floor(seconds/3600),m=Math.floor(seconds/60)%60,s=seconds%60;
  return h?h+" h "+m+" m":m?m+" m "+s+" s":s+" s";
}
function setPressed(container,attr,value){
  for(const b of $(container).querySelectorAll("button")){
    const on=b.dataset[attr]===value;
    b.setAttribute("aria-pressed",String(on));b.firstElementChild.hidden=!on;
  }
}
function draw(){
  if(!state)return;
  const to=Date.now(),from=period==="today"?new Date().setHours(0,0,0,0):to-Number(period)*DAY_MS;
  const totals=summarizeInsights(state,from,to+1);
  $("active-time").textContent=duration(totals.activeMs);$("visit-count").textContent=totals.imported.toLocaleString();
  $("tracking").dataset.kind=state.enabled&&state.hasTabs?"success":state.enabled?"warning":"info";
  $("tracking").querySelector("span").textContent=state.enabled?(state.hasTabs?"Local tracking on":"Paused · tab permission missing"):"Local tracking off";
  $("limited").hidden=!state.limited;
  $("item-head").textContent=mode==="tabs"?"Site / browser tab":mode==="visits"?"Imported site / visit time":"Site";
  $("value-head").textContent=mode==="visits"?"Source":"Active time";
  const data=mode==="visits"?state.visits.filter(v=>v.at>=from&&v.at<=to).slice().reverse():totals[mode];
  $("rows").replaceChildren();
  for(const r of data.slice(0,250)){
    const row=document.createElement("tr"),name=document.createElement("th"),value=document.createElement("td");
    name.scope="row";name.textContent=r.host;
    if(mode!=="sites"){
      const label=document.createElement("small");label.textContent=mode==="tabs"?"Tab "+r.tab.split(":").at(-1)+" · "+r.tab.slice(0,6)+(r.siteCount>1?" · "+r.siteCount+" sites":""):new Date(r.at).toLocaleString();
      name.append(label);
    }
    value.textContent=mode==="visits"?"Imported visit":duration(r.ms);
    row.append(name,value);$("rows").append(row);
  }
  $("empty").hidden=Boolean(data.length);$("table-wrap").hidden=!data.length;
  $("limited").hidden=!state.limited&&data.length<=250;
  $("limited").textContent=[state.limited?"Storage limit reached; oldest records dropped.":"",data.length>250?"Showing the first 250 rows. Export to review the rest.":""].filter(Boolean).join(" ");
}
async function refresh({fill=false}={}){
  if(refreshing)return;
  refreshing=true;try{
    state=await call("insights");
    if(fill){$("enabled").checked=state.enabled;$("exclude").value=state.excluded.join("\n");}
    draw();
  }finally{refreshing=false;}
}
for(const [id,attr,update] of [["range","days",x=>period=x],["breakdown","mode",x=>mode=x]]){
  $(id).addEventListener("click",e=>{
    const button=e.target.closest("button");if(!button)return;
    const value=button.dataset[attr];update(value);setPressed(id,attr,value);draw();
  });
}
$("preferences").addEventListener("submit",async e=>{
  e.preventDefault();
  try{
    const enabled=$("enabled").checked;
    if(enabled&&!await api.permissions.request({permissions:["tabs"]}))throw new Error("Tab permission was declined.");
    await call("local-settings",{enabled,excluded:$("exclude").value.split(/\r?\n/).map(s=>s.trim()).filter(Boolean)});
    await refresh({fill:true});notify("Privacy settings saved.");
  }catch(e){notify(e.message);}
});
$("import").addEventListener("submit",async e=>{
  e.preventDefault();
  const submit=e.submitter;if(submit?.disabled)return;
  if(submit)submit.disabled=true;
  let permitted=false;
  try{
    permitted=await api.permissions.request(H);
    if(!permitted)throw new Error("History permission was declined.");
    notify("Reading visits on this browser…");
    const r=await call("import-history",{days:Number($("import-days").value)});
    await refresh();
    notify(r.found.toLocaleString()+" visits reviewed (repeat visits are deduplicated)."+(r.truncated?" Import was limited to keep the browser responsive.":""));
  }catch(e){notify(e.message);}finally{
    if(permitted)await api.permissions.remove(H).catch(()=>{});
    if(submit)submit.disabled=false;
  }
});
$("erase").onclick=()=>$("erase-dialog").showModal();
$("erase-dialog").addEventListener("close",async()=>{
  if($("erase-dialog").returnValue!=="erase")return;
  try{await call("erase-local");await refresh();notify("Local activity erased.");}catch(e){notify(e.message);}
});
$("export").onclick=async()=>{
  try{
    const {intervals,visits}=await call("insights");
    const payload={observedIntervals:intervals,importedVisits:visits.map(({host,at})=>({host,at}))};
    const url=URL.createObjectURL(new Blob([JSON.stringify(payload,null,2)],{type:"application/json"}));
    const a=document.createElement("a");a.href=url;a.download="track-pulse-local-activity.json";a.click();setTimeout(()=>URL.revokeObjectURL(url),1500);
    notify("Local export prepared. It contains site names.");
  }catch(e){notify(e.message);}
};
refresh({fill:true}).catch(e=>notify(e.message));
window.addEventListener("focus",()=>refresh().catch(e=>notify(e.message)));
