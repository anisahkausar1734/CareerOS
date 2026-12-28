import SettingsPage from "../pages/SettingsPage.jsx";
import HelpFeedbackPage from "../pages/HelpFeedbackPage.jsx";
import {useLayoutEffect} from "react";
import {forgetWorkspaceEntry} from "../utils/workspaceHistory.js";
import ProjectsPage from "../pages/ProjectsPage";
import { AccountVerificationPage, PasswordResetPage } from "../pages/AccountSecurityPages";
import IntegrationPending from "../components/IntegrationPending";
import { IS_HOSTED_BUILD } from "../config/apiOrigin.js";
import ClosedHostedAccountPage from "../components/ClosedHostedAccountPage";
import { BrowserRouter, Routes, Route, Navigate, useLocation } from "react-router-dom";

import ThemeToggle from "../components/ThemeToggle.jsx";
import ProtectedRoute from "../components/ProtectedRoute";

import LoginPage from "../pages/LoginPage";
import RegisterPage from "../pages/RegisterPage";
import { RESUME_ATS_PATH } from "../utils/atsReview.js";
import {INTERNSHIP_ANALYZE_PATH} from "../utils/opportunityRoutes.js";
import ProjectIntelligencePage from "../pages/ProjectIntelligence/ProjectIntelligencePage";
import ResumeAnalyzer from "../pages/ResumeAnalyzer";
import ResumeAnalysisPage from "../pages/ResumeAnalysisPage";
import RoadmapPage from "../pages/RoadmapPage";
import SkillGapPage from "../pages/SkillGapPage";

import InterviewQuestionsPage from "../pages/InterviewQuestionsPage";
import JobRecommendationsPage from "../pages/JobRecommendationsPage";
import LearningResourcesPage from "../pages/LearningResourcesPage";
import NotificationCentrePage from "../pages/NotificationCentrePage.jsx";
import CareerExplorerPage from "../pages/CareerExplorerPage.jsx";
import CareerProgressPage from "../pages/CareerProgressPage";
import AdminDashboardPage from "../pages/AdminDashboardPage";
import ApplicationTrackerPage from "../pages/ApplicationTrackerPage";
import CopilotPage from "../pages/CopilotPage";
import InterviewPage from "../pages/InterviewPage";
import InterviewReportPage from "../pages/InterviewReportPage";
import StudentProfilePage from "../pages/StudentProfilePage";
import ResumeCenterPage from "../pages/ResumeCenterPage";
import ResumeRefinementPage from "../pages/ResumeRefinementPage";
import InternshipPage from "../pages/InternshipRecommendationsPage";
import ProfileEditPage from "../pages/ProfileEditPage";
import DashboardPage from "../pages/DashboardPage";
import ProfileSetupPage from "../pages/ProfileSetupPage";
import ProjectReportPage from "../pages/ProjectIntelligence/ProjectReportPage";



function StandaloneThemeToggle(){const {pathname,key}=useLocation();const standalone=["/","/register","/verify-email","/reset-password","/profile-setup"].includes(pathname);useLayoutEffect(()=>{if(standalone)forgetWorkspaceEntry(window.history.state?.idx);},[standalone,key]);return standalone?<ThemeToggle standalone/>:null;}
function AppRoutes() {
  return (
    <BrowserRouter>
      <StandaloneThemeToggle/>
      <Routes>
          <Route path="/projects" element={<ProtectedRoute><ProjectsPage /></ProtectedRoute>}/>

        <Route
          path="/"
          element={<LoginPage />}
        />

        <Route path="/verify-email" element={IS_HOSTED_BUILD ? <ClosedHostedAccountPage/> : <AccountVerificationPage/>}/>
        <Route path="/reset-password" element={IS_HOSTED_BUILD ? <ClosedHostedAccountPage/> : <PasswordResetPage/>}/>
        <Route path="/notifications" element={<ProtectedRoute><NotificationCentrePage/></ProtectedRoute>}/>
        <Route path="/help-feedback" element={<ProtectedRoute><HelpFeedbackPage/></ProtectedRoute>}/>
        <Route path="/settings" element={<ProtectedRoute><SettingsPage/></ProtectedRoute>}/>
        <Route path="/account-security" element={<ProtectedRoute><SettingsPage legacy/></ProtectedRoute>}/>
        <Route
          path="/register"
          element={IS_HOSTED_BUILD ? <ClosedHostedAccountPage/> : <RegisterPage />}
        />

         <Route
        path="/project-intelligence/:projectId"
        element={<ProtectedRoute><ProjectIntelligencePage /></ProtectedRoute>}
    />




<Route
    path="/dashboard"
    element={
        <ProtectedRoute>
            <DashboardPage />
        </ProtectedRoute>
    }
/>



        <Route
          path="/profile"
          element={
            <ProtectedRoute>
              <StudentProfilePage />
            </ProtectedRoute>
          }
        />



<Route
  path="/profile-setup"
  element={
    <ProtectedRoute standalone>
      <ProfileSetupPage />
    </ProtectedRoute>
  }
/>

       
<Route
  path="/skill-gap"
  element={
    <ProtectedRoute>
      <SkillGapPage />
    </ProtectedRoute>
  }
/>

<Route
  path="/resume-refinement"
  element={<ProtectedRoute><ResumeRefinementPage /></ProtectedRoute>}
/>

<Route
  path="/resume-center"
  element={<ProtectedRoute><ResumeCenterPage /></ProtectedRoute>}
/>

<Route
    path="/interview"
    element={<ProtectedRoute><IntegrationPending /></ProtectedRoute>}
/>

<Route path="/interview-prep" element={<ProtectedRoute><InterviewQuestionsPage /></ProtectedRoute>}/>
<Route path="/interview-questions" element={<ProtectedRoute><InterviewQuestionsPage /></ProtectedRoute>}/>

<Route
    path="/interview-report"
    element={<ProtectedRoute><IntegrationPending /></ProtectedRoute>}
/>



<Route
    path="/ats"
    element={
        <ProtectedRoute>
            <Navigate to={RESUME_ATS_PATH} replace />
        </ProtectedRoute>
    }
/>

<Route
    path="/copilot"
    element={<ProtectedRoute><CopilotPage /></ProtectedRoute>}
/>

<Route
  path="/admin"
  element={
    <ProtectedRoute>
      <IntegrationPending />
    </ProtectedRoute>
  }
/>

<Route
    path="/application-tracker"
    element={<ProtectedRoute><ApplicationTrackerPage /></ProtectedRoute>}
/>

<Route path="/career-explorer" element={<ProtectedRoute><CareerExplorerPage/></ProtectedRoute>}/>

<Route
  path="/progress"
  element={
    <ProtectedRoute>
      <CareerProgressPage />
    </ProtectedRoute>
  }
/>

<Route
  path="/resources"
  element={
    <ProtectedRoute>
      <LearningResourcesPage />
    </ProtectedRoute>
  }
/>

       <Route
  path="/internship-analyzer"
  element={<ProtectedRoute><Navigate to={INTERNSHIP_ANALYZE_PATH} replace /></ProtectedRoute>}
/>

     <Route
    path="/project-intelligence"
    element={<ProtectedRoute><ProjectIntelligencePage /></ProtectedRoute>}
/>

        <Route
  path="/roadmap"
  element={
    <ProtectedRoute>
      <RoadmapPage />
    </ProtectedRoute>
  }
/>

<Route
  path="/jobs"
  element={
    <ProtectedRoute>
      <JobRecommendationsPage />
    </ProtectedRoute>
  }
/>

<Route
  path="/internships"
  element={
    <ProtectedRoute>
  <InternshipPage />
    </ProtectedRoute>
  }
/>


<Route
    path="/profile/edit"
    element={
        <ProtectedRoute><ProfileEditPage /></ProtectedRoute>
    }
/>



<Route
  path="/career-intelligence"
  element={
    <ProtectedRoute>
      <Navigate to="/copilot?tab=insights" replace />
    </ProtectedRoute>
  }
/>


        <Route
          path="/resume"
          element={
            <ProtectedRoute>
              <ResumeCenterPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="/resume-analysis"
          element={
            <ProtectedRoute>
              <ResumeCenterPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="/ai-mentor"
          element={
            <ProtectedRoute>
              <Navigate to="/copilot?tab=guidance" replace />
            </ProtectedRoute>
          }
        />
  <Route path="/mentor" element={<ProtectedRoute><Navigate to="/copilot?tab=guidance" replace /></ProtectedRoute>}/>
  <Route
  path="/company-readiness"
  element={
    <ProtectedRoute>
      <Navigate to={INTERNSHIP_ANALYZE_PATH} replace />
    </ProtectedRoute>
  }
/>
        <Route path="*" element={<ProtectedRoute><main className="career-workspace"><section className="career-content p-6"><div className="career-panel rounded-2xl bg-white p-6"><h1 className="text-2xl font-bold">Page not found</h1><p className="mt-3">This feature may have moved. Use the search or sidebar to find it.</p></div></section></main></ProtectedRoute>}/>
      </Routes>
    </BrowserRouter>
  );
}

export default AppRoutes;