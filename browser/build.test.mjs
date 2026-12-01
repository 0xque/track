import {test} from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs/promises";
import {manifestFor} from "./build.mjs";
test("Firefox uses MV3 event page, Chromium uses service worker; privacy scope unchanged",async()=>{
 const source=JSON.parse(await fs.readFile(new URL("./manifest.json",import.meta.url),"utf8"));
 const firefox=manifestFor(source,"firefox"),chrome=manifestFor(source,"chromium");
 assert.deepEqual(firefox.background,{scripts:["worker.js"],type:"module",persistent:false});
 assert.equal(chrome.background.service_worker,"worker.js");
 assert.equal(firefox.incognito,"not_allowed");
 assert.deepEqual(firefox.optional_permissions,source.optional_permissions);
 assert.deepEqual(firefox.optional_host_permissions,source.optional_host_permissions);
 assert.equal(firefox.minimum_chrome_version,undefined);
 assert.equal(source.background.service_worker,"worker.js");
 assert.throws(()=>manifestFor(source,"other"));
});

test("runtime packages contain local Querencia CSS and legal notices, with optional history and no broad required host grant",async()=>{
 for(const target of ["chromium","firefox"]){
   const {build}=await import("./build.mjs");
   const dir=await build(target);
   const m=JSON.parse(await fs.readFile(dir+"/manifest.json","utf8"));
   assert.deepEqual(m.optional_permissions,["tabs","history"]);
   assert.equal(m.host_permissions,undefined);
   assert.deepEqual(m.options_ui,{page:"options.html",open_in_tab:true});
   for(const asset of ["options.html","options.js","protected.html","foreground.mjs","history-import.mjs","tab-protection.mjs","QUERENCIA-LICENSE","QUERENCIA-NOTICE.md"])await fs.access(dir+"/"+asset);
   for(const [source,asset] of [["tokens.css","querencia-tokens.css"],["primitives.css","querencia-primitives.css"]]){
     assert.deepEqual(await fs.readFile(dir+"/"+asset),await fs.readFile(new URL("../web/src/vendor/querencia/"+source,import.meta.url)));
   }
   const ui=await fs.readFile(dir+"/options.html","utf8");
   assert.doesNotMatch(ui,/(?:src|href)="https?:|<script[^>]*>[^<]+/);
 }
});
