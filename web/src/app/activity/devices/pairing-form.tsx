"use client";
import {useActionState,useState} from "react";
import {Button,Checkbox,Select,TextField} from "@/vendor/querencia/Primitives";
import {createIntegrationTokenAction,type TokenActionState} from "@/app/settings/actions";
export function PulsePairingForm(){
  const [state,action,pending]=useActionState<TokenActionState,FormData>(createIntegrationTokenAction,null);
  const [copied,setCopied]=useState(false);
  const [kind,setKind]=useState("activity");
  const followsFocus=kind==="browser";
  return <div className="tk-stack"><form action={action} className="tk-stack" onSubmit={()=>setCopied(false)}>
    <Select label="Collector purpose" value={kind} onChange={e=>setKind(e.target.value)} disabled={pending} options={[
      {value:"activity",label:"Coarse activity collector"},
      {value:"browser",label:"Chrome or Firefox · Study Mode protection"},
    ]}/>
    <TextField label="Device label" name="label" maxLength={80} required placeholder="Personal laptop" disabled={pending}/>
    <input type="hidden" name="scope" value={followsFocus?"focus:read":"activity:write"}/>
    {followsFocus?<Checkbox label="Also allow coarse activity sync" name="scope" value="activity:write" disabled={pending}/>:null}
    <Button variant="primary" type="submit" disabled={pending}>{pending?"Creating…":followsFocus?"Create browser token":"Create activity-only token"}</Button>
  </form>
  {state?<p role="status">{state.message}</p>:null}
  {state?.ok&&state.token?<div className="tk-stack"><p>Copy this token to the collector now. It cannot be recovered later.</p><code style={{overflowWrap:"anywhere"}}>{state.token}</code><button className="tk-button" type="button" onClick={async()=>{try{await navigator.clipboard.writeText(state.token!);setCopied(true);}catch{setCopied(false);}}}>{copied?"Copied":"Copy token"}</button></div>:null}</div>;
}
