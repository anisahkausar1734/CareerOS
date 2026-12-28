import CareerOSBrand, { CareerOSTagline } from "../components/CareerOSBrand.jsx";
import {useRef,useState} from "react";
import {Link,useNavigate} from "react-router-dom";
import {registerUser} from "../services/authservice";
import {emailError,fieldErrorProps,normalizeEmail,passwordError} from "../utils/inputValidation.js";
import FormFieldError from "../components/FormFieldError.jsx";
const field="block w-full border border-slate-300 rounded-xl p-3 mt-1";
export default function RegisterPage(){
 const nav=useNavigate(),pending=useRef(false);
 const [form,setForm]=useState({email:"",password:""}),[fields,setFields]=useState({}),[error,setError]=useState(""),[busy,setBusy]=useState(false);
 function change(e){const {name,value}=e.target;setForm(s=>({...s,[name]:value}));setFields(s=>({...s,[name]:""}));}
 async function submit(e){
  e.preventDefault();if(pending.current)return;
  const issues={email:emailError(form.email),password:passwordError(form.password)};
  setFields(issues);setError("");if(Object.values(issues).some(Boolean))return;
  pending.current=true;setBusy(true);
  try{await registerUser({...form,email:normalizeEmail(form.email)});nav("/verify-email");}
  catch(e){setError(e.response?.status===429?"Too many attempts. Try again later.":"Could not create account. Check your details and try again.");}
  finally{pending.current=false;setBusy(false);}
 }
 return <main className="career-auth-page min-h-screen bg-[#F5F3F8] grid place-items-center p-5"><section className="career-auth-card bg-white border border-slate-200 rounded-3xl shadow-lg p-8 w-full max-w-md"><CareerOSBrand className="careeros-auth-brand"/><CareerOSTagline/><h1 className="text-3xl font-bold text-[#7367F0]">Create your CareerOS account</h1><p className="text-slate-600 mt-2">Use a personal email and password. Your optional student ID is entered privately later and is not university verified.</p><form className="space-y-4 mt-6" onSubmit={submit} noValidate>
  <label className="block">Personal email<input {...fieldErrorProps("register-email",fields.email)} className={field} value={form.email} name="email" type="email" onChange={change} autoComplete="email" maxLength={254} required/><FormFieldError id="register-email" message={fields.email}/></label>
  <label className="block">Password (at least 12 characters)<input {...fieldErrorProps("register-password",fields.password)} className={field} value={form.password} name="password" type="password" onChange={change} autoComplete="new-password" minLength={12} maxLength={72} required/><FormFieldError id="register-password" message={fields.password}/></label>
  {error&&<p role="alert" className="text-red-600">{error}</p>}<p className="text-sm text-slate-500">Accounts require email verification. If delivery is configured, copy the one-time code from your mailbox and choose your password on the Verify Email page. Local synthetic testing access is an explicit exception; it does not verify an address.</p><button className="bg-[#7367F0] text-white p-3 rounded-xl w-full font-semibold" disabled={busy}>{busy?"Creating account…":"Create account"}</button></form><Link className="text-indigo-600 block mt-4" to="/">Already have an account? Sign in</Link></section></main>;
}
