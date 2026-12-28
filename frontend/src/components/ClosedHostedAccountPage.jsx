import CareerOSBrand, { CareerOSTagline } from "./CareerOSBrand.jsx";
import {Link} from "react-router-dom";
export default function ClosedHostedAccountPage() {
  return <main className="career-auth-page min-h-screen grid place-items-center p-6 bg-slate-50"><section className="career-auth-card max-w-xl rounded-2xl border border-slate-200 bg-white p-8">
    <CareerOSBrand className="careeros-auth-brand"/><CareerOSTagline/><h1 className="text-2xl font-bold text-slate-900">Private synthetic pilot</h1>
    <p className="mt-3 text-slate-600">Open registration, email verification and password recovery are disabled on this hosted build. Use only your pre-provisioned fictional pilot account. No personal information or actual student documents.</p>
    <Link className="mt-5 inline-block text-indigo-600 font-semibold" to="/">Return to sign-in</Link>
  </section></main>;
}
