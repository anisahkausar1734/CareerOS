import {useEffect,useRef,useState} from "react";
import {fixedAiRequest,GITHUB,REPOSITORY,SEARCH,VALIDATION_QUESTION,ValidationRequestError,validAccess,validCapabilities,validPreview,validationRequest} from "./hostedValidationClient.js";
import {passwordError,codeError} from "../utils/inputValidation.js";

const panel="career-panel rounded-2xl border border-slate-200 p-5 space-y-3";
const field="block w-full rounded-lg border border-slate-300 p-2 mt-1";
const button="rounded-lg bg-[#7367F0] px-4 py-2 text-white font-semibold disabled:opacity-50";
const secondary="rounded-lg border border-slate-300 px-4 py-2 font-semibold disabled:opacity-50";
const note="text-sm opacity-80";

function SecretInput({label,value,onChange,maxLength=72,disabled=false}) {
  return <label className="block text-sm">{label}<input type="password" value={value} onChange={e=>onChange(e.target.value)} maxLength={maxLength} autoComplete="off" spellCheck={false} disabled={disabled} className={field}/></label>;
}
const dateLabel = value => Number.isFinite(Date.parse(value))?new Date(value).toLocaleString():"Not provided";
function Answer({result}) {
  return <div className="rounded-xl border border-slate-200 p-3 space-y-2 break-words">
    <p className="font-semibold">Saved response: {result.status} {result.cacheHit===true?"· cache hit":""}</p>
    <p className={note}>{dateLabel(result.generatedAt)}</p>
    {result.answer&&<><p className="whitespace-pre-wrap">{result.answer.answer}</p>{Array.isArray(result.answer.nextSteps)&&<ul className="list-disc pl-5 space-y-1">{result.answer.nextSteps.map((item,i)=><li key={i}>{item}</li>)}</ul>}
      {Array.isArray(result.answer.uncertainties)&&result.answer.uncertainties.length>0&&<><p className="font-semibold">Uncertainties</p><ul className="list-disc pl-5">{result.answer.uncertainties.map((item,i)=><li key={i}>{item}</li>)}</ul></>}</>}
  </div>;
}
export default function HostedValidationConsole(){
  const [typed,setTyped]=useState(""),[access,setAccess]=useState(""),[cap,setCap]=useState(null);
  const [busy,setBusy]=useState(""),[notice,setNotice]=useState(""),[error,setError]=useState("");
  const [authorized,setAuthorized]=useState(false),[password,setPassword]=useState("");
  const [signupPassword,setSignupPassword]=useState(""),[code,setCode]=useState(""),[newPassword,setNewPassword]=useState(""),[confirm,setConfirm]=useState(""),[codePurpose,setCodePurpose]=useState("verify");
  const [jobResult,setJobResult]=useState(null),[internResult,setInternResult]=useState(null),[githubResult,setGithubResult]=useState(null);
  const [aiStatus,setAiStatus]=useState(null),[preview,setPreview]=useState(null),[adult,setAdult]=useState(false),[consent,setConsent]=useState(false),[aiResult,setAiResult]=useState(null),[history,setHistory]=useState(null),[opened,setOpened]=useState(null);
  const pending=useRef(false),[attempted,setAttempted]=useState(()=>new Set());
  useEffect(()=>{
    if(!cap)return;
    const timer=window.setTimeout(()=>{
      setTyped("");setAccess("");setCap(null);setAuthorized(false);
      setPassword("");setSignupPassword("");setCode("");setNewPassword("");setConfirm("");
      setJobResult(null);setInternResult(null);setGithubResult(null);setAiStatus(null);setPreview(null);setAiResult(null);setHistory(null);setOpened(null);setAdult(false);setConsent(false);
      setNotice("");setError("Validation expired. Access and private console data were cleared. Check the operator ledger before further attempts.");
    },Math.max(0,Date.parse(cap.expiresAt)-Date.now()));
    return ()=>window.clearTimeout(timer);
  },[cap]);
  function resetResults(){setJobResult(null);setInternResult(null);setGithubResult(null);setAiStatus(null);setPreview(null);setAiResult(null);setHistory(null);setOpened(null);setAdult(false);setConsent(false);}
  function clearPasswords(){setPassword("");setSignupPassword("");setCode("");setNewPassword("");setConfirm("");}
  async function run(label,fn){
    if(pending.current)return;
    if(label!=="lock"&&cap&&Date.parse(cap.expiresAt)<=Date.now()){setAuthorized(false);resetResults();clearPasswords();setAccess("");setCap(null);setError("Validation window expired. No request was sent.");return;}
    pending.current=true;setBusy(label);setError("");setNotice("");
    try{await fn();
      if(label!=="lock"&&cap&&Date.parse(cap.expiresAt)<=Date.now()){
        setAuthorized(false);resetResults();clearPasswords();setAccess("");setCap(null);setError("Validation expired while this action was in progress. The outcome may be unknown; inspect the operator ledger before any new attempt.");
      }
    }
    catch(e){setError(e instanceof ValidationRequestError?e.message:"The validation response was unavailable or did not match the expected format. No automatic retry will occur.");if(e instanceof ValidationRequestError&&[401,403].includes(e.status))setAuthorized(false);}
    finally{
      if(label!=="lock"&&cap&&Date.parse(cap.expiresAt)<=Date.now()){setAuthorized(false);resetResults();clearPasswords();setAccess("");setCap(null);setTyped("");setNotice("");setError("Validation expired while this action was in progress. The outcome may be unknown; inspect the operator ledger before any new attempt.");}
      pending.current=false;setBusy("");
    }
  }
  async function unlock(e){e.preventDefault();if(!validAccess(typed))return;
    const secret=typed;setTyped("");await run("unlock",async()=>{
      const value=await validationRequest(secret,"capabilities");
      if(!validCapabilities(value)||Date.parse(value.expiresAt)<=Date.now())throw new Error("Invalid capability");
      setAccess(secret);setCap(value);setAuthorized(false);resetResults();clearPasswords();
      setNotice("Validation mode confirmed by the server. Sign in using the exact approved account.");
    });
  }
  function matchingAccount(value){return value?.success===true&&value.email===cap?.account&&value.emailVerified===true;}
  async function signIn(e){e.preventDefault();if(!cap||!password)return;const value=password;setPassword("");await run("login",async()=>{
    const account=await validationRequest(access,"login",{email:cap.account,password:value});
    if(!matchingAccount(account))throw new Error("Wrong account");
    setAuthorized(true);setNotice("Approved test account signed in.");
  });}
  async function checkSession(){await run("session",async()=>{
    const account=await validationRequest(access,"me");
    if(!matchingAccount(account))throw new Error("Wrong account");
    setAuthorized(true);setNotice("Approved test account session confirmed.");
  });}
  async function signOut(){await run("logout",async()=>{await validationRequest(access,"logout",{});setAuthorized(false);resetResults();clearPasswords();setNotice("Signed out of the test account.");});}
  async function lock(){
    // Explicit lock always forgets the access secret, even if sign-out cannot be confirmed.
    await run("lock",async()=>{
      try{if(authorized)await validationRequest(access,"logout",{});}
      finally{setAccess("");setCap(null);setAuthorized(false);resetResults();clearPasswords();}
    });
  }
  async function signup(e){e.preventDefault();const issue=passwordError(signupPassword);if(issue){setError(issue);return;}const value=signupPassword;setSignupPassword("");await run("signup",async()=>{
    await validationRequest(access,"signup",{fullName:"Mail validation",email:cap.account,password:value});
    setNotice("Signup request completed. If eligible and delivered, the code will appear in the approved inbox. Confirm actual receipt.");
  });}
  async function requestCode(purpose){await run(purpose,async()=>{
    await validationRequest(access,purpose==="verify"?"requestVerification":"requestReset",{email:cap.account});
    setNotice("Code request completed. Delivery is not proven until the message is received in the approved inbox.");
  });}
  async function confirmCode(e){e.preventDefault();const issue=codeError(code)||passwordError(newPassword)||(newPassword!==confirm?"Passwords must match.":"");if(issue){setError(issue);return;}
    const payload={token:code.trim(),newPassword};setCode("");setNewPassword("");setConfirm("");
    await run("confirm",async()=>{await validationRequest(access,codePurpose==="verify"?"confirmVerification":"confirmReset",payload);setAuthorized(false);setNotice("Code confirmed. Sign in below with the chosen password. Check that the prior password no longer works after reset.");});
  }
  function oneAttempt(action,fn){
    if(attempted.has(action)||pending.current)return;
    // This is only a UI guard. The authoritative server ledger and bounds enforce credits.
    setAttempted(prev=>new Set([...prev,action]));return run(action,fn);
  }
  function search(action,setResult){return oneAttempt(action,async()=>{
    const result=await validationRequest(access,action,{...SEARCH});
    if(!Array.isArray(result?.jobs))throw new Error("Unexpected search result");
    setResult({count:result.jobs.length,cacheHit:result.cacheHit===true,fetchedAt:result.fetchedAt,source:result.source});
    setNotice("Search responded; inspect the authoritative quota ledger. No raw listing body is shown or retained by this console.");
  });}
  function reviewRepo(){return oneAttempt("github",async()=>{
    const result=await validationRequest(access,"github",{...GITHUB});
    if(result?.repositoryUrl!==REPOSITORY)throw new Error("Unexpected repository");
    const scope=result.archiveCoverage?.scopeCoverage;
    setGithubResult({tree:result.treeStatus,source:result.sourceStatus,cacheHit:result.cacheHit===true,
      regular:scope?.totalRegularFiles??null,candidates:scope?.candidateSourceFiles??result.sourceCandidates??null,inspected:scope?.inspectedUniqueFiles??null});
    setNotice("Public repository evidence returned. Scope counts describe inspection only, not project quality.");
  });}
  async function prepareAi(){await run("preview",async()=>{
    setPreview(null);setAdult(false);setConsent(false);
    const payload=fixedAiRequest(crypto.randomUUID());
    const p=await validationRequest(access,"aiPreview",payload);
    if(!validPreview(p,payload))throw new Error("Unexpected preview");
    setPreview({p,payload});setNotice("Exact request prepared locally. No generation was requested.");
  });}
  async function generateAi(){
    if(!adult||!consent||!preview||attempted.has("aiGenerate"))return;
    const payload={...preview.payload,previewToken:preview.p.previewToken,adultConfirmed:true,consent:true};
    setPreview(null);setAdult(false);setConsent(false);
    await oneAttempt("aiGenerate",async()=>{
      const r=await validationRequest(access,"aiGenerate",payload);
      if(!r?.id||!r.status)throw new Error("Unexpected AI response");
      setAiResult(r);setNotice("Request returned. Check the saved status and provider ledger. No retry or regeneration is available here.");
    });
  }
  const disabled=!!busy;
  return <main className="career-auth-page min-h-screen px-4 py-6"><div className="mx-auto max-w-4xl space-y-4">
    <header className="space-y-2"><p className="uppercase tracking-wider text-xs font-semibold">Temporary operator-only validation</p><h1 className="text-2xl font-bold">CareerOS hosted validation console</h1>
      <p className={note}>Not a student-facing release. Controls appear only after the server confirms the time-limited validation mode. Use only the configured test account and fixed test fixtures.</p></header>
    {!cap?<form className={panel} onSubmit={unlock}><SecretInput label="Operator validation access secret (64 lowercase hexadecimal characters)" value={typed} onChange={setTyped} maxLength={64} disabled={disabled}/><p className={note}>The secret is kept only in this page's memory. Enter it again after reloading. Never place it in a URL, screenshot or message.</p><button className={button} disabled={disabled||!validAccess(typed)}>Unlock validation console</button></form>:<>
      <section className={panel}><h2 className="text-lg font-bold">{cap.mode==="integration"?"Synthetic provider integration":"Controlled real-email auth only"}</h2><p>Approved account: <strong className="break-all">{cap.account}</strong></p><p>Provider scope: <strong>{cap.provider}</strong></p><p>Server validation expires: {dateLabel(cap.expiresAt)}</p><button type="button" className={secondary} disabled={!!busy} onClick={lock}>Lock console and forget access</button></section>
      <section className={panel}><h2 className="text-lg font-bold">Approved account session</h2>
        {authorized?<><p role="status">Signed in and verified.</p><button type="button" className={button} disabled={disabled} onClick={signOut}>Sign out</button></>:<form className="space-y-3" onSubmit={signIn}><SecretInput label="Approved test account password" value={password} onChange={setPassword} disabled={disabled}/><div className="flex flex-wrap gap-2"><button className={button} disabled={disabled||!password}>Sign in</button><button type="button" className={secondary} disabled={disabled} onClick={checkSession}>Check existing session</button></div></form>}
      </section>
      {cap.mode==="mail"&&<>
        <section className={panel}><h2 className="text-lg font-bold">1. Request verification delivery</h2><p className={note}>Only the approved inbox is permitted. A code request response is not proof of delivery. Check actual email receipt; do not share the code.</p>
          <form onSubmit={signup} className="space-y-3"><SecretInput label="Initial password for new test account" value={signupPassword} onChange={setSignupPassword} disabled={disabled}/><button className={button} disabled={disabled||!signupPassword}>Create test account and request verification</button></form>
          <button type="button" className={secondary} disabled={disabled} onClick={()=>requestCode("verify")}>Request verification code for existing approved account</button>
        </section>
        <section className={panel}><h2 className="text-lg font-bold">2. Confirm verification or recovery</h2><button type="button" className={secondary} disabled={disabled} onClick={()=>requestCode("reset")}>Request password reset code</button>
          <form onSubmit={confirmCode} className="space-y-3"><label className="block text-sm">Code purpose<select className={field} value={codePurpose} onChange={e=>{setCodePurpose(e.target.value);setCode("");setNewPassword("");setConfirm("");}} disabled={disabled}><option value="verify">Email verification</option><option value="reset">Password recovery</option></select></label>
            <SecretInput label="One-time code from approved inbox" value={code} onChange={setCode} maxLength={64} disabled={disabled}/><SecretInput label="Choose the new password (12 characters, maximum 72 UTF-8 bytes)" value={newPassword} onChange={setNewPassword} disabled={disabled}/><SecretInput label="Confirm password" value={confirm} onChange={setConfirm} disabled={disabled}/>
            <button className={button} disabled={disabled||!code||!newPassword||!confirm}>{codePurpose==="verify"?"Verify and set password":"Confirm password reset"}</button></form>
          <p className={note}>After reset, verify manually that the old password fails and the new password works. No student profile or provider functions exist in mail mode.</p></section>
      </>}
      {cap.mode==="integration"&&authorized&&<>
        {cap.provider==="jsearch"&&<section className={panel}><h2 className="text-lg font-bold">JSearch: fixed public search</h2><p>Software Engineer · Anywhere in India</p><p className={note}>Each explicit new search may spend a provider credit. Check the ledger first. Jobs and internships are separate requests; test only the action approved.</p>
          <div className="flex flex-wrap gap-2"><button className={button} disabled={disabled||attempted.has("jobs")} onClick={()=>search("jobs",setJobResult)}>Run one jobs search</button><button className={button} disabled={disabled||attempted.has("internships")} onClick={()=>search("internships",setInternResult)}>Run one internship search</button></div>
          {[["Jobs",jobResult],["Internships",internResult]].map(([label,result])=>result&&<p key={label} role="status">{label}: {result.count} listings · {result.cacheHit?"cache hit":"new result"} · {dateLabel(result.fetchedAt)}</p>)}
        </section>}
        {cap.provider==="github"&&<section className={panel}><h2 className="text-lg font-bold">GitHub: fixed public repository</h2><p className="break-all">{REPOSITORY}</p><p className={note}>Explicit commit-pinned evidence inspection; archive/source review uses the existing shared request cap and never executes source.</p>
          <button className={button} disabled={disabled||attempted.has("github")} onClick={reviewRepo}>Review public repository once</button>
          {githubResult&&<dl className="grid grid-cols-2 gap-2 text-sm"><dt>Tree / source status</dt><dd>{githubResult.tree} / {githubResult.source}</dd><dt>Regular files</dt><dd>{githubResult.regular??"Unknown"}</dd><dt>Eligible source files</dt><dd>{githubResult.candidates??"Unknown"}</dd><dt>Inspected source files</dt><dd>{githubResult.inspected??"Unknown"}</dd></dl>}
        </section>}
        {cap.provider==="groq"&&<section className={panel}><h2 className="text-lg font-bold">Groq: fictional context-free question</h2><p>{VALIDATION_QUESTION}</p><p className={note}>No profile, private documents, provider listings, history or related records are included. Preview and generation are separate. Only explicitly authorized generation can spend a credit.</p>
          <div className="flex flex-wrap gap-2"><button className={secondary} disabled={disabled} onClick={()=>run("AI status",async()=>{setAiStatus(await validationRequest(access,"aiStatus"));})}>Check AI availability</button>
            <button className={button} disabled={disabled||aiStatus?.enabled!==true||attempted.has("aiGenerate")} onClick={prepareAi}>Prepare exact preview</button></div>
          {aiStatus&&<p role="status">{aiStatus.enabled===true?"Configured mode reports enabled":"External AI unavailable"} · {aiStatus.model}</p>}
          {preview&&<div className="space-y-3 rounded-xl border border-slate-200 p-3"><p className="font-semibold">{preview.p.provider} · {preview.p.model} · Expires {dateLabel(preview.p.expiresAt)}</p>
            <p className={note}>Exact system instruction</p><pre className="whitespace-pre-wrap break-words text-xs">{preview.p.systemInstruction}</pre>
            <p className={note}>Exact user payload</p><pre className="whitespace-pre-wrap break-words text-xs">{preview.p.userPayload}</pre>
            <label className="flex items-start gap-2"><input type="checkbox" checked={adult} disabled={disabled} onChange={e=>setAdult(e.target.checked)}/>I confirm I am at least 18 years old.</label>
            <label className="flex items-start gap-2"><input type="checkbox" checked={consent} disabled={disabled} onChange={e=>setConsent(e.target.checked)}/>I reviewed both exact messages and authorize this request to GroqCloud, including possible processing in the United States. No private information is included.</label>
            <div className="flex flex-wrap gap-2"><button className={button} disabled={disabled||!adult||!consent} onClick={generateAi}>{preview.p.cached?"Use matching saved response":"Authorize and generate once"}</button><button className={secondary} disabled={disabled} onClick={()=>{setPreview(null);setAdult(false);setConsent(false);}}>Discard preview</button></div></div>}
          {aiResult&&<Answer result={aiResult}/>}
          <button className={secondary} disabled={disabled} onClick={()=>run("saved results",async()=>{const rows=await validationRequest(access,"aiResults");if(!Array.isArray(rows))throw new Error("Unexpected history");setHistory(rows);setOpened(null);})}>Load saved responses (no generation)</button>
          {history&&<div className="space-y-2"><p>{history.length} saved response record(s)</p>{history.map(row=><button type="button" className={secondary+" block w-full text-left"} key={row.id} disabled={disabled} onClick={()=>setOpened(row)}>{row.status} · {dateLabel(row.generatedAt)} · Open saved response</button>)}{opened&&<Answer result={opened}/>}</div>}
        </section>}
      </>}
    </>}
    {busy&&<p role="status">Waiting for the server. Do not repeat this action.</p>}
    {notice&&<p role="status" className="rounded-xl p-3 border border-slate-200">{notice}</p>}
    {error&&<p role="alert" className="rounded-xl p-3 border border-red-400">{error}</p>}
  </div></main>;
}
