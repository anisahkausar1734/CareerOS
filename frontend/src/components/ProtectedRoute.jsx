import { Navigate, useLocation } from "react-router-dom";
import {isFullInvite,hostedFeatureUnavailable} from "../config/apiOrigin.js";
import StudentWorkspace from "./StudentWorkspace";
import { useSyncExternalStore } from "react";
import { getAccount, subscribeAccount } from "../services/session.js";
function ProtectedRoute({ children, standalone = false }) {
  const account = useSyncExternalStore(subscribeAccount, getAccount, getAccount);
  const {pathname}=useLocation();
  if(account?.mailValidation===true)return pathname==="/account-security"?children:<Navigate to="/account-security" replace />;
  if(account&&isFullInvite()){
    const route={"/profile":"profile","/profile/edit":"profile","/profile-setup":"profile","/career-explorer":"explorer","/skill-gap":"skill-gap","/roadmap":"roadmap","/resources":"learning","/copilot":"copilot","/projects":"projects","/project-intelligence":"projects","/resume-center":"resume-private","/resume":"resume-private","/resume-analysis":"resume-private","/resume-refinement":"resume-refinement","/jobs":"opportunity-manual","/internships":"opportunity-manual","/application-tracker":"applications","/interview-prep":"interview-sessions","/interview-questions":"interview-sessions","/progress":"progress-snapshots","/notifications":"notifications","/help-feedback":"help-feedback"}[pathname]||(pathname.startsWith("/project-intelligence/")?"projects":null);
    if(account.emailVerified!==true)return <Navigate to="/" replace/>;
    if(route&&hostedFeatureUnavailable(route))return <StudentWorkspace><main className="career-content p-6"><h1 className="text-xl font-semibold">Feature unavailable</h1><p>This feature is not enabled for the current invitation evaluation.</p></main></StudentWorkspace>;
  }
  return account ? (standalone ? children : <StudentWorkspace>{children}</StudentWorkspace>) : <Navigate to="/" replace />;
}
export default ProtectedRoute;
