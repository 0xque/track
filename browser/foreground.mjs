import {domainOnly} from "./rules.mjs";

export const DAY_MS=86_400_000;
export const RETENTION_MS=30*DAY_MS;
export const MAX_SAMPLE_GAP_MS=45_000;
export const MAX_INTERVALS=2_000;
export const MAX_VISITS=3_000;
export const EMPTY_INSIGHTS=()=>({version:1,enabled:false,excluded:[],intervals:[],visits:[],limited:false});
export const matchesHost=(host,suffix)=>host===suffix||host.endsWith("."+suffix);
export const permittedHost=(url,excluded=[])=>{
  const host=domainOnly(url);
  return host&&!excluded.some(s=>matchesHost(host,s))?host:null;
};

export function normalizeExclusions(items){
  if(!Array.isArray(items)||items.length>100)throw new Error("Enter up to 100 exclusions.");
  const values=[...new Set(items.map(s=>typeof s==="string"?s.trim().toLowerCase():""))];
  if(values.some(s=>!s||domainOnly("https://"+s)!==s))throw new Error("Use domain names without URLs, paths, or ports.");
  return values;
}

export function observeTab(tab,window,scope,excluded){
  if(!tab?.active||tab.incognito||tab.discarded||tab.pendingUrl||tab.status!=="complete"||
     !window?.focused||window.incognito||window.type!=="normal"||
     tab.windowId!==window.id||!Number.isSafeInteger(tab.id)||tab.id<0||!scope)return null;
  const host=permittedHost(tab.url,excluded);
  return host?{host,tab:scope+":"+tab.id}:null;
}

/** Only charge between timely observations of the same foreground tab and hostname.
 * Only a trusted, timely browser transition may close the old interval without a matching endpoint.
 */
export function foregroundSample(anchor,observed,at,{transition=false,certainEnd=false}={}){
  if(!Number.isSafeInteger(at)||at<0)return {next:null,row:null};
  const next=observed?{...observed,at}:null;
  if(!anchor||at<=anchor.at||at-anchor.at>MAX_SAMPLE_GAP_MS)return {next,row:null};
  if(!(transition?certainEnd:next&&anchor.tab===next.tab&&anchor.host===next.host))return {next,row:null};
  return {next,row:{host:anchor.host,tab:anchor.tab,from:anchor.at,to:at}};
}

export function appendInterval(rows,row){
  if(!row)return rows;
  const last=rows.at(-1);
  if(last&&last.host===row.host&&last.tab===row.tab&&last.to===row.from)
    return [...rows.slice(0,-1),{...last,to:row.to}];
  // Time can move backwards after a clock correction. Never charge a window twice.
  if(last&&row.from<last.to){
    if(last.to>=row.to)return rows;
    row={...row,from:last.to};
  }
  return [...rows,row];
}

export function cleanInsights(input,now){
  const s=input?.version===1?input:EMPTY_INSIGHTS();
  const min=now-RETENTION_MS;
  const excluded=Array.isArray(s.excluded)?s.excluded:[];
  const intervals=(s.intervals??[]).filter(r=>r.to>min&&!excluded.some(x=>matchesHost(r.host,x)))
    .map(r=>r.from<min?{...r,from:min}:r);
  const visits=(s.visits??[]).filter(r=>r.at>=min&&!excluded.some(x=>matchesHost(r.host,x)));
  return {...s,intervals:intervals.slice(-MAX_INTERVALS),visits:visits.slice(-MAX_VISITS),
    limited:Boolean(s.limited||intervals.length>MAX_INTERVALS||visits.length>MAX_VISITS)};
}

export function mergeVisits(existing,incoming){
  return [...new Map([...existing,...incoming].map(r=>[r.id,r])).values()].sort((a,b)=>a.at-b.at);
}

export function summarizeInsights(s,from,to){
  const bySite=new Map(),byTab=new Map();
  let activeMs=0, imported=0;
  for(const r of s.intervals){
    const ms=Math.min(to,r.to)-Math.max(from,r.from);
    if(ms<=0)continue;
    activeMs+=ms;
    bySite.set(r.host,(bySite.get(r.host)??0)+ms);
    const tab=byTab.get(r.tab)??{tab:r.tab,ms:0,siteTimes:new Map()};
    tab.ms+=ms;
    tab.siteTimes.set(r.host,(tab.siteTimes.get(r.host)??0)+ms);
    byTab.set(r.tab,tab);
  }
  for(const r of s.visits)if(r.at>=from&&r.at<to)imported++;
  const byAmount=(a,b)=>b.ms-a.ms||a.host.localeCompare(b.host);
  return {activeMs,imported,sites:[...bySite].map(([host,ms])=>({host,ms})).sort(byAmount),
    tabs:[...byTab.values()].map(({tab,ms,siteTimes})=>{
      const [host]=[...siteTimes].sort((a,b)=>b[1]-a[1]||a[0].localeCompare(b[0]))[0];
      return {tab,host,ms,siteCount:siteTimes.size};
    }).sort(byAmount)};
}
