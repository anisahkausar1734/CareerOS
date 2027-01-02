import {useRef,useState} from "react";
import {Link,useNavigate} from "react-router-dom";
import {registerUser} from "../services/authservice";
import {emailError,fieldErrorProps,normalizeEmail,nameError} from "../utils/inputValidation.js";
import FormFieldError from "../components/FormFieldError.jsx";
import AuthPageLayout from "../components/AuthPageLayout.jsx";
import {isFullInvite,fullInviteRelease} from "../config/apiOrigin.js";

export default function RegisterPage(){
 const navigate=useNavigate(),pending=useRef(false),full=isFullInvite(),release=fullInviteRelease();
 const [adult,setAdult]=useState(false),[consent,setConsent]=useState(false),[form,setForm]=useState({email:"",fullName:"",inviteToken:""}),[fields,setFields]=useState({}),[error,setError]=useState(""),[busy,setBusy]=useState(false);
 function change(e){const {name,value}=e.target;setForm(v=>({...v,[name]:value}));setFields(v=>({...v,[name]:""}));}
 async function submit(e){e.preventDefault();if(pending.current)return;const issues={email:emailError(form.email)};if(full){issues.fullName=nameError(form.fullName,{max:60});issues.inviteToken=/^[0-9a-f]{64}$/.test(form.inviteToken.trim())?"":"Enter your private 64-character invitation.";}setFields(issues);setError("");if(Object.values(issues).some(Boolean)||full&&(!adult||!consent))return;pending.current=true;setBusy(true);
  try{const payload={email:normalizeEmail(form.email),...(full?{fullName:form.fullName.trim(),inviteToken:form.inviteToken.trim(),adult:true,privacyVersion:release.privacyVersion}:{})};setForm(v=>({...v,inviteToken:""}));await registerUser(payload);navigate("/verify-email");}
  catch(e){setError(e.response?.status===429?"Too many attempts. Try again later.":"Could not create the account. Check your details and try again.");}finally{pending.current=false;setBusy(false);}
 }
 return <AuthPageLayout title="Create your account" description={full?"Use your invited email address. After verification, you’ll set your password.":"Start with your email. After you verify it, you’ll set your password."} footer={<p>Already have an account? <Link to="/">Sign in</Link></p>}>
  <form className="auth-form" onSubmit={submit} noValidate>
   {full&&<><label htmlFor="register-name">Display name</label><input id="register-name" name="fullName" autoComplete="name" maxLength={60} required value={form.fullName} onChange={change} {...fieldErrorProps("register-name",fields.fullName)}/><FormFieldError id="register-name" message={fields.fullName}/><label htmlFor="register-invite">Private invitation</label><input id="register-invite" type="password" name="inviteToken" autoComplete="off" maxLength={64} required value={form.inviteToken} onChange={change} {...fieldErrorProps("register-invite",fields.inviteToken)}/><FormFieldError id="register-invite" message={fields.inviteToken}/><div className="auth-consents"><label><input type="checkbox" checked={adult} onChange={e=>setAdult(e.target.checked)}/> I confirm I am at least 18.</label><label><input type="checkbox" checked={consent} onChange={e=>setConsent(e.target.checked)}/> I agree to the evaluation privacy notice (version {release.privacyVersion}).</label><details><summary>Read privacy and evaluation details</summary><p>This invite-only adult evaluation stores your account and own learning records with Render and MongoDB Atlas. Brevo processes your email address, verification purpose and one-time codes for account security. Do not enter third-party records or private identifiers. Any available external AI, live search or GitHub review requires separate consent at the point of use. You can export or withdraw through Settings. Active-record removal is planned within seven days of the evaluation end; separately retained backups and email-delivery metadata may remain. Contact {release.contact} for privacy and removal requests. Privacy version {release.privacyVersion}.</p></details></div></>}
   <label htmlFor="register-email">Personal email</label><input id="register-email" name="email" type="email" autoComplete="email" maxLength={254} required placeholder="you@example.com" value={form.email} onChange={change} {...fieldErrorProps("register-email",fields.email)}/><FormFieldError id="register-email" message={fields.email}/>
   {error&&<p role="alert">{error}</p>}<p className="auth-verification-hint">We’ll email a one-time code if the address is eligible. No password is set until you verify the code.</p><button className="auth-primary" disabled={busy||full&&(!adult||!consent)}>{busy?"Sending verification…":"Continue to verification"}</button>
  </form>
 </AuthPageLayout>;
}
