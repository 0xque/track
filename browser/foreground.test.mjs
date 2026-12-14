import {test} from "node:test";
import assert from "node:assert/strict";
import {observeTab,foregroundSample,appendInterval,cleanInsights,normalizeExclusions,summarizeInsights,EMPTY_INSIGHTS,RETENTION_MS,MAX_INTERVALS} from "./foreground.mjs";

const w={id:1,focused:true,type:"normal"};
const t=(id,url="https://learn.example.org/handout?secret=1")=>({id,url,active:true,windowId:1,status:"complete"});
const a={host:"learn.example.org",tab:"run:1"},b={...a,tab:"run:2"};

test("normalizes a hostname without retaining URL, and skips private, pending, unsafe and excluded tabs",()=>{
  assert.deepEqual(observeTab(t(1),w,"run",[]),a);
  assert.equal(observeTab(t(1),w,"run",["example.org"]),null);
  assert.equal(observeTab(t(1),w,"run",["notexample.org"]).host,a.host);
  assert.equal(observeTab({...t(1),pendingUrl:"https://elsewhere.example/"},w,"run",[]),null);
  assert.equal(observeTab({...t(1),incognito:true},w,"run",[]),null);
  assert.equal(observeTab(t(1),{...w,focused:false},"run",[]),null);
  assert.equal(observeTab(t(1),{...w,incognito:true},"run",[]),null);
  assert.equal(observeTab(t(1,"about:reader"),w,"run",[]),null);
  assert.equal(observeTab(t(1,"https://例子.example/"),w,"run",[]).host,"xn--fsqu00a.example");
  assert.deepEqual(normalizeExclusions([" Example.org ","example.org"]),["example.org"]);
  assert.throws(()=>normalizeExclusions(["first.example/path"]));
});

test("separates tabs on the same site; known switch charges old tab, never new tab",()=>{
  const first=foregroundSample(null,a,1000);
  assert.equal(first.row,null);
  assert.equal(foregroundSample(first.next,b,3000).row,null);
  const switched=foregroundSample(first.next,b,3000,{transition:true,certainEnd:true});
  assert.deepEqual(switched,{next:{...b,at:3000},row:{...a,from:1000,to:3000}});
  const tick=foregroundSample(switched.next,b,15000);
  const summary=summarizeInsights({...EMPTY_INSIGHTS(),intervals:[switched.row,tick.row]},0,20000);
  assert.equal(summary.activeMs,14000);
  assert.deepEqual(summary.sites,[{host:a.host,ms:14000}]);
  assert.deepEqual(summary.tabs,[{...b,ms:12000,siteCount:1},{...a,ms:2000,siteCount:1}]);
  const combined=summarizeInsights({...EMPTY_INSIGHTS(),intervals:[switched.row,tick.row,{...b,host:"second.example",from:15000,to:20000}]},0,20000);
  assert.equal(combined.tabs.length,2);
  assert.deepEqual(combined.tabs[0],{...b,ms:17000,siteCount:2});
});

test("drops uncertain gaps, idle/locked transitions, and wall-clock rollback",()=>{
  const anchor={...a,at:10000};
  for(const [obs,at,flags] of [[a,59000,{}],[a,9000,{}],[null,11000,{}],[null,11000,{transition:true}],[{...a,host:"other.example"},12000,{}]]){
    assert.equal(foregroundSample(anchor,obs,at,flags).row,null);
  }
  assert.equal(foregroundSample(anchor,null,12000,{transition:true,certainEnd:true}).row.to,12000);
});

test("contiguous records merge and retention/exclusion/caps do not inflate durations",()=>{
  let rows=appendInterval([],{...a,from:10,to:20});
  rows=appendInterval(rows,{...a,from:20,to:30});
  assert.deepEqual(rows,[{...a,from:10,to:30}]);
  assert.equal(appendInterval(rows,{...a,from:10,to:25}).length,1);
  rows=appendInterval(rows,{...b,from:25,to:35});
  assert.deepEqual(rows[1],{...b,from:30,to:35});
  const old={...a,from:1,to:2};
  const s=cleanInsights({...EMPTY_INSIGHTS(),intervals:[old,...rows]},RETENTION_MS+15);
  assert.equal(s.intervals.length,2);assert.equal(s.intervals[0].from,15);
  assert.equal(cleanInsights({...s,excluded:["example.org"]},40).intervals.length,0);
  const limited=cleanInsights({...EMPTY_INSIGHTS(),intervals:Array(MAX_INTERVALS+20).fill(rows[0])},40);
  assert.equal(limited.intervals.length,MAX_INTERVALS);assert.equal(limited.limited,true);
});
