import CareerOSBrand, { CareerOSTagline } from "../components/CareerOSBrand.jsx";
import {useRef,useState} from "react";
import {Link,useNavigate} from "react-router-dom";
import {registerUser} from "../services/authservice";
import {emailError,fieldErrorProps,normalizeEmail,passwordError} from "../utils/inputValidation.js";
import FormFieldError from "../components/FormFieldError.jsx";
import {isFullInvite,fullInviteRelease} from "../config/apiOrigin.js";
import {nameError} from "../utils/inputValidation.js";
import PasswordField from "../components/PasswordField.jsx";
const field="block w-full border border-slate-300 rounded-xl p-3 mt-1";
export default function RegisterPage(){
 const nav=useNavigate(),pending=useRef(false);
 const [adult,setAdult]=useState(false),[consent,setConsent]=useState(false);
 const full=isFullInvite(),release=fullInviteRelease();
 const [form,setForm]=useState({email:"",password:"",fullName:"",inviteToken:""}),[fields,setFields]=useState({}),[error,setError]=useState(""),[busy,setBusy]=useState(false);
 function change(e){const {name,value}=e.target;setForm(s=>({...s,[name]:value}));setFields(s=>({...s,[name]:""}));}
 async function submit(e){
  e.preventDefault();if(pending.current)return;
  const issues={email:emailError(form.email),password:passwordError(form.password)};
  if(full){issues.fullName=nameError(form.fullName,{max:60});issues.inviteToken=/^[0-9a-f]{64}$/.test(form.inviteToken.trim())?"":"Enter your private 64-character invitation.";}
  setFields(issues);setError("");if(Object.values(issues).some(Boolean)||full&&(!adult||!consent))return;
  pending.current=true;setBusy(true);
  try{const payload={email:normalizeEmail(form.email),password:form.password,...(full?{fullName:form.fullName.trim(),inviteToken:form.inviteToken.trim(),adult:true,privacyVersion:release.privacyVersion}:{})};setForm(f=>({...f,password:"",inviteToken:""}));await registerUser(payload);nav("/verify-email");}
  catch(e){setError(e.response?.status===429?"Too many attempts. Try again later.":"Could not create account. Check your details and try again.");}
  finally{pending.current=false;setBusy(false);}
 }
 return <main className="career-auth-page min-h-screen bg-[#F5F3F8] grid place-items-center p-5"><section className="career-auth-card bg-white border border-slate-200 rounded-3xl shadow-lg p-8 w-full max-w-md"><CareerOSBrand className="careeros-auth-brand"/><CareerOSTagline/><h1 className="text-3xl font-bold text-[#7367F0]">Create your CareerOS account</h1><p className="text-slate-600 mt-2">{full?"Use only your invited address and a private invitation.":"Use your personal email and password. Student ID is optional, private and not university verified."}</p><form className="space-y-4 mt-6" onSubmit={submit} noValidate>
  {full&&<><p className="text-sm">Invite-only evaluation for adults. Your account and own learning records are stored with Render/MongoDB Atlas; email address and verification codes are processed by Brevo. Do not enter third-party records or private identifiers. External AI, live search and GitHub inspection are disabled. Export or withdraw through Settings; contact {release.contact} for privacy and removal requests. Active record removal is planned within seven days of the evaluation end; separately retained backups and delivery metadata may remain. Privacy version {release.privacyVersion}.</p><label className="block">Display name<input name="fullName" className={field} maxLength={60} value={form.fullName} onChange={change}/><FormFieldError id="fullName" message={fields.fullName}/></label><label className="block">Private invitation<input type="password" name="inviteToken" className={field} maxLength={64} autoComplete="off" value={form.inviteToken} onChange={change}/><FormFieldError id="inviteToken" message={fields.inviteToken}/></label><label className="flex gap-2"><input type="checkbox" checked={adult} onChange={e=>setAdult(e.target.checked)}/>I confirm I am at least 18 years old.</label><label className="flex gap-2"><input type="checkbox" checked={consent} onChange={e=>setConsent(e.target.checked)}/>I read the evaluation privacy notice and acknowledge version {release.privacyVersion}.</label></>}<label className="block">Personal email<input {...fieldErrorProps("register-email",fields.email)} className={field} value={form.email} name="email" type="email" onChange={change} autoComplete="email" maxLength={254} required/><FormFieldError id="register-email" message={fields.email}/></label>
  <div><label className="block" htmlFor="register-password">Password (at least 12 characters)</label><PasswordField {...fieldErrorProps("register-password",fields.password)} className={field} value={form.password} name="password" onChange={change} autoComplete="new-password" minLength={12} maxLength={72} required/><FormFieldError id="register-password" message={fields.password}/></div>
  {error&&<p role="alert" className="text-red-600">{error}</p>}<p className="text-sm text-slate-500">If email delivery is configured, verify your email with the one-time code and choose your sign-in password. Local synthetic access is not email verification.</p><button className="bg-[#7367F0] text-white p-3 rounded-xl w-full font-semibold" disabled={busy||full&&(!adult||!consent)}>{busy?"Creating account…":"Create account"}</button></form><Link className="text-indigo-600 block mt-4" to="/">Already have an account? Sign in</Link></section></main>;
}
