import {test} from "node:test";
import assert from "node:assert/strict";
import {readVisits} from "./history-import.mjs";
import {mergeVisits,summarizeInsights,EMPTY_INSIGHTS,DAY_MS} from "./foreground.mjs";
const now=40*DAY_MS, good="https://docs.example/q?secret=1";
const history={
  search:async()=>[{url:good,title:"private title",visitCount:1000},{url:good},{url:"https://excluded.example/?secret=2"},{url:"about:config"}],
  getVisits:async({url})=>{
    assert.equal(url,good);
    return [{visitId:"1",visitTime:now-200},{visitId:"1",visitTime:now-200},{visitId:"2",visitTime:now-200},
      {visitId:"3",visitTime:now-2*DAY_MS},{visitId:"4",visitTime:now-10,isLocal:false},{visitId:"5",visitTime:now+10}];
  },
};
test("explicit history import emits real in-range visit records; no title, URL, or dwell; repeats dedupe",async()=>{
  const {items,truncated}=await readVisits(history,{days:1,now,excluded:["excluded.example"]});
  assert.equal(truncated,false);assert.equal(items.length,2);
  assert.deepEqual(Object.keys(items[0]),["id","host","at"]);assert.equal(items[0].host,"docs.example");
  assert.ok(!JSON.stringify(items).includes("secret"));
  const visits=mergeVisits(items,items);
  const s=summarizeInsights({...EMPTY_INSIGHTS(),visits},0,now);
  assert.equal(s.imported,2);assert.equal(s.activeMs,0);assert.deepEqual(s.sites,[]);
});
test("import can fail or be truncated without reading excluded pages",async()=>{
  await assert.rejects(readVisits(history,{days:31,now}));
  await assert.rejects(readVisits(history,{days:1,now,keepGoing:()=>false}),/cancelled/);
  let calls=0;
  const more={search:async()=>Array.from({length:261},(_,i)=>({url:"https://docs.example/"+i})),getVisits:async()=>{calls++;return [];}};
  assert.equal((await readVisits(more,{days:1,now})).truncated,true);
  assert.equal(calls,180);
});
