import {useRef,useState} from "react";
import {useNavigate,useLocation,Link} from "react-router-dom";
import {emailError,fieldErrorProps,normalizeEmail,passwordError} from "../utils/inputValidation.js";
import FormFieldError from "../components/FormFieldError.jsx";
import PasswordField from "../components/PasswordField.jsx";
import AuthPageLayout from "../components/AuthPageLayout.jsx";
import {IS_HOSTED_BUILD,isFullInvite} from "../config/apiOrigin.js";
import {loginUser} from "../services/authservice";
import {getStudentProfile} from "../services/studentProfileService";

export default function LoginPage(){
 const navigate=useNavigate(),location=useLocation(),pending=useRef(false);
 const [form,setForm]=useState({email:"",password:""}),[fields,setFields]=useState({}),[error,setError]=useState(""),[busy,setBusy]=useState(false);
 function change(e){const {name,value}=e.target;setForm(v=>({...v,[name]:value}));setFields(v=>({...v,[name]:""}));}
 async function submit(e){e.preventDefault();if(pending.current)return;const issues={email:emailError(form.email),password:passwordError(form.password,{newPassword:false})};setFields(issues);setError("");if(Object.values(issues).some(Boolean))return;pending.current=true;setBusy(true);
  try{const response=await loginUser({...form,email:normalizeEmail(form.email)});if(response.mailValidation===true){navigate("/account-security",{replace:true});return;}try{await getStudentProfile(response.email);navigate("/dashboard");}catch(profileError){navigate(profileError.response?.status===404?"/profile-setup":"/dashboard");}}
  catch(loginError){setError(loginError.response?.status===429?"Too many attempts. Try again later.":"Sign-in failed. Check your credentials or verify your email.");}finally{pending.current=false;setBusy(false);}
 }
 const closed=IS_HOSTED_BUILD&&!isFullInvite();
 return <AuthPageLayout title="Welcome back" description="Sign in to continue your career plan." footer={closed?<p>Closed pilot. Use your approved synthetic account. New registration, verification, and recovery are unavailable.</p>:<p>New to CareerOS? <Link to="/register">Create an account</Link></p>}>
  {location.state?.accountMessage&&<p role="status" className="auth-message">{location.state.accountMessage}</p>}
  <form className="auth-form" onSubmit={submit} noValidate>
   <label htmlFor="login-email">Email address</label><input id="login-email" name="email" type="email" autoComplete="username" maxLength={254} required placeholder="you@example.com" value={form.email} onChange={change} {...fieldErrorProps("login-email",fields.email)}/><FormFieldError id="login-email" message={fields.email}/>
   <label htmlFor="login-password">Password</label><PasswordField id="login-password" name="password" passwordLabel="password" autoComplete="current-password" maxLength={72} required placeholder="Enter your password" value={form.password} onChange={change} {...fieldErrorProps("login-password",fields.password)}/><FormFieldError id="login-password" message={fields.password}/>
   {error&&<p role="alert">{error}</p>}<button className="auth-primary" type="submit" disabled={busy}>{busy?"Signing in…":"Sign in"}</button>
  </form>
  {!closed&&<nav className="auth-links" aria-label="Account help"><Link to="/verify-email">Verify email or resend code</Link><Link to="/reset-password">Forgot password?</Link></nav>}
 </AuthPageLayout>;
}
