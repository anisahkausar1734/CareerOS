import { useState } from "react";
import { useNavigate, useLocation, Link } from "react-router-dom";
import { loginUser } from "../services/authservice";
import backgroundImage from "../assets/login-bg1.jpg";
import { getStudentProfile } from "../services/studentProfileService";

function LoginPage() {

const navigate = useNavigate();
const location = useLocation();

const [formData, setFormData] = useState({
email: "",
password: ""
});

const handleChange = (e) => {


setFormData({
  ...formData,
  [e.target.name]: e.target.value
});


};

const handleSubmit = async (e) => {


e.preventDefault();

try {

  const response =
    await loginUser(formData);

  try {

    await getStudentProfile(response.email);

    navigate("/dashboard");

}
catch (error) {

    navigate(error.response?.status===404?"/profile-setup":"/dashboard");

}

} catch (error) {

  alert(
    error.response?.status===429 ? "Too many attempts. Try again later." : "Sign-in failed. Check your credentials or verify your email."
  );

}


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
      CareerOS
    </h1>

    <p
  className="
    text-center
    text-lg
    text-white/90
    mb-8
  "
>
  AI-Powered Career Growth Platform
</p>

    {location.state?.accountMessage&&<p role="status" className="text-sm mb-4 bg-white/20 rounded-xl p-3">{location.state.accountMessage}</p>}
<form
      onSubmit={handleSubmit}
      className="space-y-5"
    >

      <div>

  <label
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
    type="email"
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

</div>

      <div>

  <label
    className="
      block
      mb-2
      text-white
      font-medium
    "
  >
    Password
  </label>

  <input
    type="password" autoComplete="current-password"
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

</div>

      <button
        type="submit"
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
        Login
      </button>

    </form>
<div className="flex flex-wrap justify-between gap-3 mt-4 text-sm"><Link to="/verify-email" className="underline">Verify email / resend code</Link><Link to="/reset-password" className="underline">Forgot password?</Link></div>

    <p
      className="
        text-center
        mt-6
        text-white/80
      "
    >
      Don't have an account?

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

    </p>

  </div>

</div>

);

}

export default LoginPage;
