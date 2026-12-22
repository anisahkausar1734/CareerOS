import { getAccount, getIdentity, subscribeAccount } from "../services/session.js";
import { useLayoutEffect, useRef } from "react";
import { rememberSidebarScroll, restoreSidebarScroll, resetSidebarScroll } from "../utils/sidebarScroll.js";
import {
  LayoutDashboard,
  User,
  Target,
  Map,
  BookOpen,
  FolderGit2,
  FileText,
  PenSquare,
  BarChart,
  Briefcase,
  ClipboardList,
  SearchCheck,
  FileSearch,
  TrendingUp,
  Bot,
  MessageSquare,
  Sparkles
} from "lucide-react";


import {
  Link,
  useLocation,
  useNavigate
} from "react-router-dom";

// Any sign-in/sign-out or account refresh clears this non-sensitive UI state.
subscribeAccount(resetSidebarScroll);

function Sidebar() {

  const navigate = useNavigate();

  const location = useLocation();

  const role =
    getIdentity("role");

  const scrollRef=useRef(null);
  useLayoutEffect(()=>{
    const element=scrollRef.current;
    if(!element)return;
    restoreSidebarScroll(element);
    const resized=()=>restoreSidebarScroll(element);
    window.addEventListener("resize",resized);
    return ()=>{
      window.removeEventListener("resize",resized);
      if(getAccount())rememberSidebarScroll(element);
    };
  },[]);

  const menuClass = (path) => `
career-nav-link
flex
items-center
gap-3
px-3
py-2.5
rounded-xl
transition-all
duration-200
text-[14px]
font-medium

${
location.pathname === path
? `
bg-[#F4F2FF]
text-[#7367F0]
`
: `
text-slate-600
hover:bg-slate-50
hover:text-slate-900
`
}
`;

  return (

    <nav
ref={scrollRef}
aria-label="CareerOS navigation"
onScroll={e=>rememberSidebarScroll(e.currentTarget)}
onClickCapture={e=>rememberSidebarScroll(e.currentTarget)}
className="
career-sidebar
fixed
left-0
top-0
h-screen
w-[240px]
overflow-y-auto
bg-white
border-r
border-[#ECEAF5]
px-4
py-4
"
>

      {/* LOGO */}

      <div
className="
career-sidebar-brand
flex
items-center
gap-2
px-2
pb-5
border-b
border-[#F0EEF8]
mb-5
"
>

       <div
className="
w-8
h-8
rounded-xl
bg-[#7367F0]
flex
items-center
justify-center
text-white
"
>

          <Sparkles size={20} />

        </div>

        <h1 className="
          text-lg
font-semibold
text-slate-800
          font-bold
        ">
          CareerOS
        </h1>

      </div>


      {/* CORE */}

      <Section title="CORE" />
<Link to="/account-security" className={menuClass("/account-security")} aria-current={location.pathname === "/account-security" ? "page" : undefined}>Account Security</Link>

<div className="space-y-2">

  <Link
    to="/dashboard"
    className={menuClass("/dashboard")} aria-current={location.pathname === "/dashboard" ? "page" : undefined}
  >
    <LayoutDashboard size={16}
strokeWidth={1.8}/>
    Home
  </Link>

  <Link
    to="/profile"
    className={menuClass("/profile")} aria-current={location.pathname === "/profile" ? "page" : undefined}
  >
    <User size={16}
strokeWidth={1.8}/>
    My Profile
  </Link>

<Link
    to="/copilot"
    className={menuClass("/copilot")} aria-current={location.pathname === "/copilot" ? "page" : undefined}
  >
    <Bot size={16}
strokeWidth={1.8}/>
    Career Copilot
  </Link>

</div>

      {/* CAREER PLANNING */}

      <Section title="CAREER PLANNING" />

      <div className="space-y-2">

        <Link
          to="/skill-gap"
          className={menuClass("/skill-gap")} aria-current={location.pathname === "/skill-gap" ? "page" : undefined}
        >
          <Target size={16}
strokeWidth={1.8}/>
          Skill Gap Analysis
        </Link>

        <Link
          to="/roadmap"
          className={menuClass("/roadmap")} aria-current={location.pathname === "/roadmap" ? "page" : undefined}
        >
          <Map size={16}
strokeWidth={1.8}/>
          Career Roadmap
        </Link>

        <Link
          to="/resources"
          className={menuClass("/resources")} aria-current={location.pathname === "/resources" ? "page" : undefined}
        >
          <BookOpen size={16}
strokeWidth={1.8}/>
          Learning Resources
        </Link>

      </div>



      {/* CAREER READINESS */}

      <Section title="PROJECTS & RESUME" />

<div className="space-y-2">

  <Link
    to="/project-intelligence"
    className={menuClass("/project-intelligence")} aria-current={location.pathname === "/project-intelligence" ? "page" : undefined}
  >
    <FolderGit2 size={16}
strokeWidth={1.8}/>
    Project Portfolio
  </Link>

  <Link
    to="/resume-center"
    className={menuClass("/resume-center")} aria-current={location.pathname === "/resume-center" ? "page" : undefined}
  >
    <FileText size={16}
strokeWidth={1.8}/>
    Resume Center
  </Link>

  <Link
    to="/resume-refinement"
    className={menuClass("/resume-refinement")} aria-current={location.pathname === "/resume-refinement" ? "page" : undefined}
  >
    <PenSquare size={16}
strokeWidth={1.8}/>
    Resume Refinement
  </Link>

  <Link
    to="/ats"
    className={menuClass("/ats")} aria-current={location.pathname === "/ats" ? "page" : undefined}
  >
    <BarChart size={16}
strokeWidth={1.8}/>
    ATS Analysis
  </Link>

</div>


      {/* OPPORTUNITIES */}

     <Section title="OPPORTUNITIES" />

<div className="space-y-2">

  <Link
    to="/jobs"
    className={menuClass("/jobs")} aria-current={location.pathname === "/jobs" ? "page" : undefined}
  >
    <Briefcase size={16}
strokeWidth={1.8}/>
    Job Recommendations
  </Link>

  <Link
    to="/internships"
    className={menuClass("/internships")} aria-current={location.pathname === "/internships" ? "page" : undefined}
  >
    <ClipboardList size={16}
strokeWidth={1.8}/>
    Internship Opportunities
  </Link>

  <Link
    to="/internship-analyzer"
    className={menuClass("/internship-analyzer")} aria-current={location.pathname === "/internship-analyzer" ? "page" : undefined}
  >
    <SearchCheck size={16}
strokeWidth={1.8}/>
    Internship Analyzer
  </Link>

  <Link
    to="/application-tracker"
    className={menuClass("/application-tracker")} aria-current={location.pathname === "/application-tracker" ? "page" : undefined}
  >
    <FileSearch size={16}
strokeWidth={1.8}/>
    Application Tracker
  </Link>

</div>



{/* INTERVIEW SECTION  */}




<Section title="INTERVIEW PREPARATION" />

<div className="space-y-2">

  <Link
    to="/interview-prep"
    className={menuClass("/interview-prep")} aria-current={location.pathname === "/interview-prep" ? "page" : undefined}
  >
    <MessageSquare size={16}
strokeWidth={1.8}/>
    Interview Prep
  </Link>

</div>



      {/* TRACKING */}

      <Section title="CAREER READINESS" />

<div className="space-y-2">

  <Link
    to="/progress"
    className={menuClass("/progress")} aria-current={location.pathname === "/progress" ? "page" : undefined}
  >
    <TrendingUp size={16}
strokeWidth={1.8}/>
    Career Progress
  </Link>


</div>

<div
  className="
    career-sidebar-support
    mt-8
    rounded-2xl
    bg-gradient-to-br
    from-[#F7F5FF]
    to-[#EEF2FF]
    p-4
  "
>
  <div className="mb-3">

    <p
      className="
        font-semibold
        text-sm
        text-slate-800
      "
    >
      Career Copilot
    </p>

    <p
      className="
        text-xs
        text-slate-500
        mt-1
        leading-relaxed
      "
    >
      Get personalized career guidance,
      roadmaps and interview support.
    </p>

  </div>

  <button
    onClick={() => navigate("/copilot?tab=guidance")}
    className="
      w-full
      bg-[#7367F0]
      text-white
      py-2
      rounded-xl
      text-xs
      font-medium
    "
  >
    Chat Now
  </button>

</div>

      {
        role === "ADMIN" && (

          <>

            <Link
              to="/admin"
              className={menuClass("/admin")} aria-current={location.pathname === "/admin" ? "page" : undefined}
            >
              <User size={16}
strokeWidth={1.8}/>
              Admin Dashboard
            </Link>
          </>
        )
      }

     

    </nav>

  );

}

function Section({ title }) {
  return (
    <p
      className="
      career-nav-section
      px-3
      mt-6
      mb-2
      text-[10px]
      font-semibold
      uppercase
      tracking-[0.18em]
      text-slate-400
      "
    >
      {title}
    </p>
  );
}

export default Sidebar;