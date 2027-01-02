import CareerOSBrand,{CareerOSTagline} from "./CareerOSBrand.jsx";
import ThemeToggle from "./ThemeToggle.jsx";
import "../styles/authPages.css";

const benefits=[
 ["Plan your direction","Explore roles and build a practical next-step roadmap."],
 ["Grow your evidence","Track skills and projects you can show."],
 ["Prepare for placements","Build a resume and practise interviews."],
];
export default function AuthPageLayout({title,description,children,footer}){
 return <main className="career-auth-page auth-page">
  <div className="auth-topbar"><CareerOSBrand className="careeros-auth-brand"/><CareerOSTagline/><ThemeToggle/></div>
  <p className="auth-feature-inline">Plan your career, grow skills and projects, and prepare for placements.</p>
  <div className="auth-layout">
   <aside className="auth-intro"><p className="auth-kicker">Your student career workspace</p><h1>Make your next step clearer.</h1><p className="auth-intro-copy">CareerOS brings your career planning and preparation into one place.</p><ul>{benefits.map(([heading,copy])=><li key={heading}><span aria-hidden="true" className="auth-check">✓</span><div><strong>{heading}</strong><p>{copy}</p></div></li>)}</ul></aside>
   <section className="auth-form-panel" aria-labelledby="auth-title"><h2 id="auth-title">{title}</h2><p className="auth-description">{description}</p>{children}{footer&&<div className="auth-footer">{footer}</div>}</section>
  </div>
 </main>;
}
