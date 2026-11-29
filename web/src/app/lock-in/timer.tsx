"use client";
import {useCallback,useEffect,useRef,useState} from "react";
import type {TargetOption} from "@/lib/lock-in/target-types";
import type {Session} from "@/lib/lock-in/sessions";
import { SessionDesk } from "./session-desk";
import type {LockInCommand} from "@/lib/lock-in/commands";
type Snapshot={ok:true;serverNow:number;session:Session|null;recent:Session[];result?:Session};
export function LockInTimer({targets,timeZone}:{targets:TargetOption[];timeZone:string}){
  const [snapshot,setSnapshot]=useState<Snapshot|null>(null);
  const [now,setNow]=useState(0);
  const [offset,setOffset]=useState(0);
  const [pending,setPending]=useState(false);
  const [error,setError]=useState("");
  const [notice,setNotice]=useState("");
  const busy=useRef(false),requestEpoch=useRef(0);
  const apply=useCallback((s:Snapshot,started:number)=>{
    const received=Date.now();setSnapshot(s);setOffset(s.serverNow-(started+received)/2);setNow(received);
  },[]);
  const refresh=useCallback(async()=>{
    if(busy.current)return;
    const epoch=++requestEpoch.current,t=Date.now();
    try{
      const response=await fetch("/api/lock-in",{cache:"no-store",signal:AbortSignal.timeout(8000)});
      if(!response.ok)throw new Error("Could not load session");
      const s=await response.json() as Snapshot;
      if(!s.ok||typeof s.serverNow!=="number")throw new Error("Invalid response");
      if(epoch===requestEpoch.current){apply(s,t);setError("");}
    }catch{if(epoch===requestEpoch.current)setError("Connection unavailable. Session remains on the server.");}
  },[apply]);
  const invalidate=useCallback(()=>{requestEpoch.current++;},[]);
  useEffect(()=>{
    const first=window.setTimeout(()=>void refresh(),0);
    const sync=window.setInterval(()=>void refresh(),5000);
    const tick=window.setInterval(()=>setNow(Date.now()),500);
    return()=>{window.clearTimeout(first);window.clearInterval(sync);window.clearInterval(tick);invalidate();};
  },[refresh,invalidate]);
  const command=async(c:LockInCommand)=>{
    if(busy.current)return false;
    busy.current=true;requestEpoch.current++;setPending(true);setError("");setNotice("");
    try{
      const t=Date.now(),r=await fetch("/api/lock-in",{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify(c),signal:AbortSignal.timeout(10000)});
      const s=await r.json();
      if(!r.ok||!s.ok)throw new Error(typeof s.error==="string"?s.error:"Update failed");
      apply(s as Snapshot,t);
      if(c.command==="save")setNotice(s.result?.logId ? "Session saved to Focus." : "Session saved. Focus logs count whole minutes.");
      if(c.command==="discard")setNotice("Session discarded; no focus log was created.");
      return true;
    }catch(e){setError(e instanceof Error?e.message:"Connection unavailable");return false;}
    finally{busy.current=false;setPending(false);void refresh();}
  };
  return (
    <SessionDesk targets={targets} timeZone={timeZone} ready={snapshot !== null}
      session={snapshot?.session ?? null} recent={snapshot?.recent ?? []}
      now={Math.round(now + offset)} pending={pending} error={error} notice={notice}
      onCommand={command} onRetry={() => void refresh()} />
  );
}
