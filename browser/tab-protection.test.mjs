import {test} from "node:test";
import assert from "node:assert/strict";
import {coverMatchingTabs} from "./tab-protection.mjs";
const base={windowId:1,status:"complete",active:true};
test("covers only finished matching normal tabs, rechecks changed URLs, and never leaks original address",async()=>{
  const tabs=[{...base,id:1,url:"https://social.example/private"},{...base,id:2,url:"https://notsocial.example/"},
    {...base,id:3,url:"http://sub.social.example/",incognito:true},{...base,id:4,url:"https://social.example/",windowId:2},
    {...base,id:5,url:"https://social.example/",pendingUrl:"https://study.example/"},{...base,id:6,url:"https://social.example/changed"}];
  const calls=[];
  const api={windows:{getAll:async()=>[{id:1,type:"normal"},{id:2,type:"normal",incognito:true}]},
    tabs:{query:async()=>tabs,get:async id=>id===6?{...tabs[5],url:"https://study.example/"}:tabs[id-1],update:async(...args)=>calls.push(args)},
    runtime:{getURL:page=>"moz-extension://fixture/"+page}};
  await coverMatchingTabs(api,["social.example"],()=>true);
  assert.deepEqual(calls,[[1,{url:"moz-extension://fixture/protected.html"}]]);
  await coverMatchingTabs(api,["social.example"],()=>false);
  assert.equal(calls.length,1);
});
