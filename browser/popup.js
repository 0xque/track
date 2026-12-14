import {blockConfig} from "./blocker.mjs";
import {parseRuleText} from "./rules.mjs";
const api=globalThis.browser??globalThis.chrome;
const $=id=>document.getElementById(id);
let pairedServer="";
async function send(type,extra={}){
  try{
    const s=await api.runtime.sendMessage({type,...extra});
    if(!s.ok){$("notice").textContent=s.error;return;}
    $("notice").textContent="";
    $("pair").hidden=!!s.server;$("controls").hidden=!s.server;$("rule-settings").hidden=!s.server||!s.enabled;pairedServer=s.server;
    $("local-status").dataset.kind=s.localEnabled&&s.hasTabs?"success":"info";
    $("local-status").querySelector("span").textContent=s.localEnabled?(s.hasTabs?"Local tracking on":"Local tracking paused · tab permission missing"):"Local tracking off";
    const blocking=Number(s.blockUntil)>Date.now();$("block-form").hidden=blocking||s.autoFocus;$("auto-form").hidden=!s.server||blocking||s.autoFocus;$("stop-block").hidden=!blocking&&!s.autoFocus;$("block-status").textContent=blocking?"Blocking until "+new Date(s.blockUntil).toLocaleTimeString():"No active block";if(s.autoFocus)$("block-status").textContent="Automatic · "+s.autoStatus;if(blocking||s.autoFocus)$("block-settings").open=true;
    if(type==="status"||type==="rules"||type==="pair"){ $("rule-text").value=(s.rules??[]).map(r=>r.suffix+","+r.category).join("\n");$("exclusions").value=(s.excluded??[]).join("\n"); }
    $("enable-rules").textContent=s.domainRulesEnabled?"Update rules":"Enable and save rules";
    $("pause").textContent=s.enabled?"Pause sync":"Enable coarse sync";
    $("sync").hidden=!s.enabled;
    $("pause").dataset.enabled=String(s.enabled);
    $("status").textContent=(s.server?(s.enabled?"Coarse sync on":"Coarse sync off"):"Not connected")+" · "+s.queued+" queued · "+s.dropped+" dropped"+(s.error?" · "+s.error:"");
  }catch{$("notice").textContent="Extension unavailable";}
}
$("pair").addEventListener("submit",async e=>{
  e.preventDefault();
  try{
    const url=new URL($("server").value);
    if(url.protocol!=="https:"||url.pathname!=="/"||url.username||url.password||url.search||url.hash)throw new Error("Enter an HTTPS server origin.");
    if(!await api.permissions.request({origins:[url.origin+"/*"]}))throw new Error("Permission denied.");
    await send("pair",{server:url.origin,token:$("token").value.trim(),sync:$("enable-sync").checked});$("token").value="";
  }catch(e){$("notice").textContent=e.message;}
});
$("pause").onclick=()=>send($("pause").dataset.enabled==="true"?"pause":"resume");
$("sync").onclick=()=>send("sync");
$("disconnect").onclick=()=>send("disconnect");
$("rules").addEventListener("submit",async e=>{
  e.preventDefault();
  try{
    const config=parseRuleText($("rule-text").value,$("exclusions").value);
    if(!await api.permissions.request({permissions:["tabs"]}))throw new Error("Tab permission denied.");
    await send("rules",{enabled:true,...config});
  }catch(e){$("notice").textContent=e.message;}
});
$("disable-rules").onclick=()=>send("rules",{enabled:false});
$("block-form").addEventListener("submit",async e=>{
  e.preventDefault();
  try{
    const c=blockConfig($("block-domains").value.split(/\r?\n/).map(x=>x.trim()).filter(Boolean),Number($("block-minutes").value),pairedServer);
    if(!await api.permissions.request({origins:c.origins}))throw new Error("Site permission denied.");
    await send("start-block",{domains:c.domains,minutes:c.minutes,coverExisting:$("block-cover").checked});
  }catch(e){$("notice").textContent=e.message;}
});
$("auto-form").addEventListener("submit",async e=>{
  e.preventDefault();
  try{
    const c=blockConfig($("auto-domains").value.split(/\r?\n/).map(x=>x.trim()).filter(Boolean),1,pairedServer);
    if(!await api.permissions.request({origins:c.origins}))throw new Error("Site permission denied.");
    await send("start-auto",{domains:c.domains,coverExisting:$("auto-cover").checked});
  }catch(e){$("notice").textContent=e.message;}
});
$("stop-block").onclick=()=>send("stop-block");
$("insights").onclick=()=>api.runtime.openOptionsPage().catch(()=>{$("notice").textContent="Could not open local activity.";});
send("status");
