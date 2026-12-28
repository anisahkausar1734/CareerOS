import {helpFeatureForPath} from "../utils/helpCentre.js";
import {getAccount,getIdentity,subscribeAccount} from "../services/session.js";
import CareerOSBrand from "./CareerOSBrand.jsx";
import {useLayoutEffect,useRef} from "react";
import {rememberSidebarScroll,restoreSidebarScroll,resetSidebarScroll} from "../utils/sidebarScroll.js";
import {LayoutDashboard,Compass,User,Target,Map,BookOpen,FolderGit2,FileText,PenSquare,Briefcase,ClipboardList,GraduationCap,TrendingUp,Bot,MessageSquare,CircleHelp,Settings,PanelLeftClose} from "lucide-react";
import {Link,useLocation} from "react-router-dom";
import "../styles/careerSidebar.css";

// Any account refresh clears non-sensitive, in-memory sidebar scroll state.
subscribeAccount(resetSidebarScroll);

function SidebarSection({title,children}){
 return <section className="career-sidebar-group" aria-label={title}><h2 className="career-nav-section">{title}</h2><div className="career-sidebar-links">{children}</div></section>;
}
function SidebarItem({to,icon:Icon,children,state,active}){
 const {pathname}=useLocation();
 const selected=active===undefined?pathname===to:active;
 return <Link to={to} state={state} className="career-nav-link" aria-current={selected?"page":undefined}><Icon size={17} strokeWidth={1.8} aria-hidden="true"/><span>{children}</span></Link>;
}
export default function Sidebar({visible=true,onCollapse}){
 const {pathname}=useLocation(),role=getIdentity("role"),scrollRef=useRef(null);
 useLayoutEffect(()=>{
  const element=scrollRef.current;
  if(!element)return;
  restoreSidebarScroll(element);
  const resized=()=>restoreSidebarScroll(element);
  window.addEventListener("resize",resized);
  return()=>{window.removeEventListener("resize",resized);if(getAccount())rememberSidebarScroll(element);};
 },[visible]);
 return <nav className="career-sidebar career-grouped-sidebar" aria-label="CareerOS navigation">
  <div className="career-sidebar-brand">
   <CareerOSBrand/>
   {onCollapse&&<button type="button" data-sidebar-collapse className="workspace-nav-button workspace-sidebar-collapse" aria-label="Collapse sidebar" title="Collapse sidebar" aria-expanded={true} aria-controls="workspace-sidebar" onClick={onCollapse}><PanelLeftClose size={18}/></button>}
  </div>
  <div className="career-sidebar-scroll" ref={scrollRef} onScroll={e=>rememberSidebarScroll(e.currentTarget)} onClickCapture={e=>rememberSidebarScroll(e.currentTarget)}>
   <SidebarSection title="Workspace">
    <SidebarItem to="/dashboard" icon={LayoutDashboard}>Home</SidebarItem>
    <SidebarItem to="/copilot" icon={Bot}>Career Copilot</SidebarItem>
   </SidebarSection>
   <SidebarSection title="Discover & Plan">
    <SidebarItem to="/career-explorer" icon={Compass}>Career Explorer</SidebarItem>
    <SidebarItem to="/roadmap" icon={Map}>Career Roadmap</SidebarItem>
    <SidebarItem to="/skill-gap" icon={Target}>Skill Gap Analysis</SidebarItem>
    <SidebarItem to="/resources" icon={BookOpen}>Learning Resources</SidebarItem>
   </SidebarSection>
   <SidebarSection title="Build & Prepare">
    <SidebarItem to="/project-intelligence" icon={FolderGit2} active={pathname==="/projects"||pathname==="/project-intelligence"||pathname.startsWith("/project-intelligence/")}>Project Intelligence</SidebarItem>
    <SidebarItem to="/resume-center" icon={FileText} active={pathname==="/resume-center"||pathname.startsWith("/resume-center/")||pathname==="/resume"||pathname==="/resume-analysis"||pathname==="/ats"}>Resume Centre</SidebarItem>
    <SidebarItem to="/resume-refinement" icon={PenSquare}>Resume Refinement</SidebarItem>
    <SidebarItem to="/interview-prep" icon={MessageSquare} active={pathname==="/interview-prep"||pathname==="/interview-questions"}>Interview &amp; Placement Prep</SidebarItem>
   </SidebarSection>
   <SidebarSection title="Opportunities">
    <SidebarItem to="/jobs" icon={Briefcase}>Job Opportunities</SidebarItem>
    <SidebarItem to="/internships" icon={GraduationCap}>Internship Opportunities</SidebarItem>
    <SidebarItem to="/application-tracker" icon={ClipboardList}>Application Tracker</SidebarItem>
   </SidebarSection>
   <SidebarSection title="Your Journey">
    <SidebarItem to="/progress" icon={TrendingUp}>Career Progress</SidebarItem>
    <SidebarItem to="/profile" icon={User} active={pathname==="/profile"||pathname==="/profile/edit"}>My Profile</SidebarItem>
   </SidebarSection>
   {role==="ADMIN"&&<SidebarSection title="Administration"><SidebarItem to="/admin" icon={User}>Admin Dashboard</SidebarItem></SidebarSection>}
  </div>
  <div className="career-sidebar-footer" aria-label="Support and settings">
   <SidebarItem to="/help-feedback" icon={CircleHelp} state={{feature:helpFeatureForPath(pathname)}}>Help &amp; Feedback</SidebarItem>
   <SidebarItem to="/settings" icon={Settings} active={pathname==="/settings"||pathname==="/account-security"}>Settings</SidebarItem>
  </div>
 </nav>;
}
