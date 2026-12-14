import {DAY_MS,RETENTION_MS,permittedHost} from "./foreground.mjs";

const MAX_PAGES=180, MAX_SCAN=12_000, MAX_RESULT=2_500, MAX_RUNTIME=10_000;

/** Caller must obtain an explicit, temporary history grant in a visible user gesture. */
export async function readVisits(history,{days,now,excluded=[],keepGoing=()=>true,clock=Date.now}){
  if(!Number.isSafeInteger(now)||now<0||!Number.isInteger(days)||days<1||days>30)
    throw new Error("Choose a range of 1 to 30 days.");
  const min=Math.max(0,now-Math.min(days*DAY_MS,RETENTION_MS));
  const deadline=clock()+MAX_RUNTIME;
  const pages=await history.search({text:"",startTime:min,endTime:now,maxResults:MAX_PAGES});
  let truncated=pages.length>=MAX_PAGES, scanned=0;
  const items=new Map(), urls=new Set();
  for(const page of pages.slice(0,MAX_PAGES)){
    if(!keepGoing())throw new Error("Import cancelled.");
    if(clock()>=deadline){truncated=true;break;}
    const host=permittedHost(page.url,excluded);
    if(!host||urls.has(page.url))continue;
    urls.add(page.url);
    for(const visit of await history.getVisits({url:page.url})){
      if(!keepGoing())throw new Error("Import cancelled.");
      if(++scanned>MAX_SCAN||items.size>=MAX_RESULT||clock()>=deadline){
        truncated=true;
        return {items:[...items.values()],truncated};
      }
      const t=typeof visit.visitTime==="number"?Math.floor(visit.visitTime):-1;
      if(!Number.isSafeInteger(t)||t<min||t>now||visit.isLocal===false||
         typeof visit.visitId!=="string"||!/^\d{1,24}$/.test(visit.visitId))continue;
      // The unique visit identifier disambiguates two events with the same timestamp.
      // The history entry identifier, origin URL, exact path and title are not retained.
      const id=t+":"+visit.visitId;
      items.set(id,{id,host,at:t});
    }
  }
  if(!keepGoing())throw new Error("Import cancelled.");
  return {items:[...items.values()],truncated};
}
