import CareerOSBrand, { CareerOSTagline } from "../components/CareerOSBrand.jsx";
import { useRef, useState } from "react";
import { useNavigate, useLocation, Link } from "react-router-dom";
import {emailError,fieldErrorProps,normalizeEmail,passwordError} from "../utils/inputValidation.js";
import FormFieldError from "../components/FormFieldError.jsx";
import PasswordField from "../components/PasswordField.jsx";
import { IS_HOSTED_BUILD,isFullInvite } from "../config/apiOrigin.js";
import { loginUser } from "../services/authservice";
import backgroundImage from "../assets/login-bg1.jpg";
import { getStudentProfile } from "../services/studentProfileService";

function LoginPage() {

const navigate = useNavigate();
const location = useLocation();

const pending=useRef(false),[busy,setBusy]=useState(false),[error,setError]=useState(""),[fields,setFields]=useState({});
const [formData, setFormData] = useState({
email: "",
password: ""
});

const handleChange = (e) => {


setFormData({
  ...formData,
  [e.target.name]: e.target.value
});
setFields(f=>({...f,[e.target.name]:""}));


};

const handleSubmit = async (e) => {


e.preventDefault();
if(pending.current)return;
const issues={email:emailError(formData.email),password:passwordError(formData.password,{newPassword:false})};
setFields(issues);setError("");if(Object.values(issues).some(Boolean))return;
pending.current=true;setBusy(true);

try {

  const response =
    await loginUser({...formData,email:normalizeEmail(formData.email)});

  if(response.mailValidation===true){navigate("/account-security",{replace:true});return;}

  try {

    await getStudentProfile(response.email);

    navigate("/dashboard");

}
catch (error) {

    navigate(error.response?.status===404?"/profile-setup":"/dashboard");

}

} catch (error) {

  setError(error.response?.status===429 ? "Too many attempts. Try again later." : "Sign-in failed. Check your credentials or verify your email.");

}finally{pending.current=false;setBusy(false)}

};

return (
<div
  className="
    career-auth-page career-auth-login
    min-h-screen
    bg-cover
    bg-center
    flex
    items-center
    justify-center
    relative
  "
  style={{
    backgroundImage:
      "url(" + backgroundImage + ")"
  }}
>

  <div
  className="
    absolute
    inset-0
    career-auth-shade bg-black/60
    pointer-events-none
  "
/>

  <div
    className="
      relative
      z-10
      w-full
      max-w-lg
      mx-4
      career-auth-card backdrop-blur-xl
      bg-white/10
      border
      border-white/20
      rounded-3xl
      shadow-2xl
      p-10
      text-white
    "
  >

    <h1
      className="
        text-6xl
        font-bold
        text-center
        mb-4
      "
    >
      <CareerOSBrand className="careeros-auth-brand"/>
    </h1>
    <CareerOSTagline/>

    <p
  className="
    text-center
    text-lg
    text-white/90
    mb-8
  "
>
  Your evidence-based career planning workspace
</p>

    {location.state?.accountMessage&&<p role="status" className="text-sm mb-4 bg-white/20 rounded-xl p-3">{location.state.accountMessage}</p>}
<form
      onSubmit={handleSubmit} noValidate
      className="space-y-5"
    >

      <div>

  <label htmlFor="login-email"
    className="
      block
      mb-2
      text-white
      font-medium
    "
  >
    Email Address
  </label>

  <input
    type="email" {...fieldErrorProps("login-email",fields.email)} autoComplete="username" maxLength={254}
    name="email"
    placeholder="Enter your email"
    value={formData.email}
    onChange={handleChange}
    required
    className="
      w-full
      p-4
      rounded-xl
      bg-white/20
      border
      border-white/20
      text-white
      placeholder-gray-300
      outline-none
    "
  />
  <FormFieldError id="login-email" message={fields.email} className="text-sm text-white bg-red-700/80 rounded p-2"/>

</div>

      <div>

  <label htmlFor="login-password"
    className="
      block
      mb-2
      text-white
      font-medium
    "
  >
    Password
  </label>

  <PasswordField
    {...fieldErrorProps("login-password",fields.password)} maxLength={72} autoComplete="current-password"
    name="password"
    placeholder="Enter your password"
    value={formData.password}
    onChange={handleChange}
    required
    className="
      w-full
      p-4
      rounded-xl
      bg-white/20
      border
      border-white/20
      text-white
      placeholder-gray-300
      outline-none
    "
  />
  <FormFieldError id="login-password" message={fields.password} className="text-sm text-white bg-red-700/80 rounded p-2"/>

</div>

      <button
        type="submit" disabled={busy}
        className="
          w-full
          py-4
          rounded-xl
          bg-white
          text-black
          font-semibold
          hover:scale-105
          transition
          duration-300
        "
      >
        {busy?"Signing in…":"Sign in"}
      </button>

    </form>
{error&&<p role="alert" className="mt-3 bg-red-100 text-red-900 p-3 rounded-xl">{error}</p>}
{IS_HOSTED_BUILD&&!isFullInvite()?<p className="mt-4 text-sm text-white/90">Closed pilot: use your approved synthetic account. New registration, verification and password recovery are unavailable here.</p>:<>
<div className="flex flex-wrap justify-between gap-3 mt-4 text-sm"><Link to="/verify-email" className="underline">Verify email / resend code</Link><Link to="/reset-password" className="underline">Forgot password?</Link></div>

    <p
      className="
        text-center
        mt-6
        text-white/80
      "
    >
      {isFullInvite()?"Have a private invitation?":"Don't have an account?"}

      <Link
        to="/register"
        className="
          ml-2
          font-semibold
          text-white
          hover:underline
        "
      >
        Register
      </Link>

    </p></>}

  </div>

</div>

);

}

export default LoginPage;
