import {matchesHost} from "./foreground.mjs";
import {domainOnly} from "./rules.mjs";

export function shouldCover(tab,domains){
  if(!Number.isSafeInteger(tab?.id)||tab.id<0||tab.incognito||tab.discarded||tab.pendingUrl||tab.status!=="complete")return false;
  const host=domainOnly(tab.url);
  return Boolean(host&&domains.some(d=>matchesHost(host,d)));
}

export async function coverMatchingTabs(api,domains,stillActive,id){
  const windows=await api.windows.getAll({windowTypes:["normal"]});
  const normal=new Set(windows.filter(w=>w.type==="normal"&&!w.incognito).map(w=>w.id));
  const tabs=await api.tabs.query({});
  // Apply only to regular, already loaded tabs, and re-read each before touching it.
  for(const tab of tabs){
    if(!stillActive())return;
    if((id!==undefined&&id!==tab.id)||!normal.has(tab.windowId)||!shouldCover(tab,domains))continue;
    let current;
    try{current=await api.tabs.get(tab.id);}catch{continue;}
    if(!stillActive())return;
    if(current.url!==tab.url||!normal.has(current.windowId)||!shouldCover(current,domains))continue;
    // Do not send the blocked address to the extension page. Browser Back stays available.
    try{await api.tabs.update(tab.id,{url:api.runtime.getURL("protected.html")});}catch{/* Closed or unavailable tab. */}
  }
}
