"use client";
import {useEffect,useRef,useState,type ReactNode} from "react";
import { Button } from "@/vendor/querencia/Primitives";
import {phaseAlert,type PhaseMarker} from "@/lib/lock-in/alerts";
export function ZenMode({children}:{children:ReactNode}){
  const dialog=useRef<HTMLDialogElement>(null);
  function enter(){
    try{dialog.current?.showModal();}catch{/* Dialog unavailable; timer remains accessible. */}
  }
  return <>
    <Button variant="ghost" onClick={enter}>Enter Zen mode</Button>
    <dialog ref={dialog} aria-label="Zen focus timer" className="lock-in-zen">
      <div className="lock-in-zen-inner"><Button autoFocus onClick={()=>dialog.current?.close()}>Exit Zen mode (Esc)</Button>{children}</div>
    </dialog>
  </>;
}
export function PhaseAlerts({marker}:{marker:PhaseMarker|null}){
  const [enabled,setEnabled]=useState(false);
  const [notice,setNotice]=useState("");
  const previous=useRef<PhaseMarker|null>(null);
  const id=marker?.id,phase=marker?.phase,round=marker?.round;
  useEffect(()=>{
    const next=id&&phase&&round!==undefined?{id,phase,round}:null;
    const message=phaseAlert(previous.current,next);
    previous.current=next;
    if(!message)return;
    // Announce only a phase boundary, not every second.
    if(enabled&&"Notification" in window&&Notification.permission==="granted"){
      try{new Notification("Track Lock-In",{body:message,tag:"track-lock-in-phase"});}catch{/* Foreground announcement still works. */}
    }
    const timer=window.setTimeout(()=>setNotice(message),0);
    return()=>window.clearTimeout(timer);
  },[id,phase,round,enabled]);
  return <div className="tk-stack">
    <Button variant="ghost" aria-pressed={enabled} onClick={async()=>{
      if(enabled){setEnabled(false);return;}
      if(!("Notification" in window)){setNotice("Desktop notifications are not supported here.");return;}
      try{const p=await Notification.requestPermission();setEnabled(p==="granted");setNotice(p==="granted"?"Alerts enabled while this page is open.":"Notifications not enabled.");}catch{setNotice("Notifications unavailable.");}
    }}>{enabled?"Disable phase notifications":"Enable phase notifications"}</Button>
    <p role="status" aria-live="polite">{notice}</p>
    <small>Phase notifications are optional and require this page to remain open.</small>
  </div>;
}
