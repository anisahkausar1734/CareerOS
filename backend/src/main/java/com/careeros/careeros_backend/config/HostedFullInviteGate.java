package com.careeros.careeros_backend.config;

import jakarta.servlet.http.*;
import java.util.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Positive, mode-specific raw path and resolved handler gates. Never release
 * legacy provider endpoints or arbitrary uploaded third-party documents. */
final class HostedFullInviteGate {
    static final String OWN_RESUME_HEADER="X-CareerOS-Own-Resume";
    private static final String ID="[A-Za-z0-9_-]{1,128}",EMAIL="[A-Za-z0-9._+@%\\-]{3,254}";
    private static final int DEFAULT_JSON=8192, LARGE_JSON=128*1024, MULTIPART=3*1024*1024;
    private enum Body { NONE, EMPTY_JSON, JSON, MULTIPART }
    private record Rule(String verb,Pattern path,String controller,String method,Body body,int cap,Set<String> allowed,Set<String> required){}
    private static Rule r(String verb,String path,String controller,String method,Body body,int cap,String allowed,String required){
        return new Rule(verb,Pattern.compile(path),controller+"Controller",method,body,cap,keys(allowed),keys(required));
    }
    private static Set<String> keys(String s){return s.isEmpty()?Set.of():Set.of(s.split(","));}
    private static Rule n(String verb,String path,String c,String m){return r(verb,path,c,m,Body.NONE,0,"","");}
    private static Rule q(String verb,String path,String c,String m,String allowed,String required){return r(verb,path,c,m,Body.NONE,0,allowed,required);}
    private static Rule empty(String verb,String path,String c,String m,String allowed){return r(verb,path,c,m,Body.EMPTY_JSON,16,allowed,"");}
    private static Rule j(String verb,String path,String c,String m){return r(verb,path,c,m,Body.JSON,DEFAULT_JSON,"","");}
    private static Rule large(String verb,String path,String c,String m){return r(verb,path,c,m,Body.JSON,LARGE_JSON,"","");}
    private static Rule pdf(String path,String c,String m){return r("POST",path,c,m,Body.MULTIPART,MULTIPART,"","");}
    private static final List<Rule> RULES=List.of(
        n("GET","/api/beta/status","HostedBeta","status"),j("POST","/api/beta/signup","HostedBeta","signup"),j("POST","/api/beta/withdraw","HostedBeta","withdraw"),
        n("GET","/api/auth/csrf","Auth","csrf"),n("GET","/api/auth/me","Auth","me"),j("POST","/api/auth/login","Auth","login"),empty("POST","/api/auth/logout","Auth","logout",""),
        j("POST","/api/auth/verification/request","Auth","requestVerification"),j("POST","/api/auth/verification/confirm","Auth","confirmVerification"),
        j("POST","/api/auth/password/reset/request","Auth","requestReset"),j("POST","/api/auth/password/reset/confirm","Auth","confirmReset"),j("POST","/api/auth/password/change","Auth","changePassword"),
        n("GET","/api/privacy/export","Privacy","exportOwn"),
        n("GET","/api/ai/copilot/status","CentralAi","status"),n("GET","/api/ai/copilot/results","CentralAi","results"),q("DELETE","/api/ai/copilot/results/"+ID,"CentralAi","delete","expectedRevision","expectedRevision"),
        j("POST","/api/ai/copilot/preview","CentralAi","preview"),j("POST","/api/ai/copilot/generate","CentralAi","generate"),
        j("POST","/api/project-evidence/analyze","PublicRepositoryEvidence","analyzePublic"),j("POST","/api/jobs/search","JobRecommendation","searchJobs"),j("POST","/api/internships/search","Internship","search"),
        n("GET","/api/beta/profile","HostedBetaProfile","getOwn"),j("POST","/api/beta/profile","HostedBetaProfile","saveOwn"),j("PUT","/api/beta/profile","HostedBetaProfile","editOwn"),
        j("POST","/api/student-profile","StudentProfile","saveProfile"),n("GET","/api/student-profile/"+EMAIL,"StudentProfile","getProfile"),j("PUT","/api/student-profile/"+EMAIL,"StudentProfile","updateProfile"),
        n("GET","/api/users/profile/"+EMAIL,"UserProfile","getProfile"),
        n("GET","/api/career/skill-gap/me","SkillGap","getOwnSkillGap"),empty("POST","/api/career/skill-gap/me","SkillGap","saveOwnSkillGap",""),
        n("GET","/api/roadmap/me","LocalRoadmap","getOwnRoadmap"),j("POST","/api/roadmap/me/progress","LocalRoadmap","updateOwnProgress"),n("GET","/api/resources/me","LearningResource","getOwnResources"),j("POST","/api/copilot/me","LocalCareerCopilot","askOwn"),
        n("GET","/api/portfolio/me","LocalPortfolio","listOwn"),large("POST","/api/portfolio/me","LocalPortfolio","createOwn"),n("GET","/api/portfolio/me/"+ID,"LocalPortfolio","getOwn"),large("PUT","/api/portfolio/me/"+ID,"LocalPortfolio","editOwn"),n("DELETE","/api/portfolio/me/"+ID,"LocalPortfolio","deleteOwn"),j("PUT","/api/portfolio/me/"+ID+"/improvements","LocalPortfolio","updateOwnProgress"),
        large("POST","/api/applications","Application","addApplication"),n("GET","/api/applications/me","Application","listOwn"),large("PUT","/api/applications/"+ID+"/details","Application","editOwn"),q("PUT","/api/applications/"+ID,"Application","updateStatus","status,expectedRevision","status,expectedRevision"),q("DELETE","/api/applications/"+ID,"Application","deleteApplication","expectedRevision","expectedRevision"),
        j("PUT","/api/applications/"+ID+"/requirements","ApplicationResumeAssociation","editRequirements"),n("GET","/api/applications/"+ID+"/resume-association","ApplicationResumeAssociation","getOwn"),j("PUT","/api/applications/"+ID+"/resume-association","ApplicationResumeAssociation","changeOwn"),q("GET","/api/applications/"+ID+"/resume-association/file","ApplicationResumeAssociation","downloadOwn","slot,expectedRevision","slot,expectedRevision"),
        j("POST","/api/internship-analysis/me","LocalInternshipAnalysis","analyzeOwn"),n("GET","/api/opportunities/context","LocalOpportunity","context"),
        n("GET","/api/interview-practice/bank","InterviewPractice","bank"),n("GET","/api/interview-practice/sessions","InterviewPractice","list"),large("POST","/api/interview-practice/sessions","InterviewPractice","start"),n("GET","/api/interview-practice/sessions/"+ID,"InterviewPractice","get"),large("PUT","/api/interview-practice/sessions/"+ID,"InterviewPractice","change"),q("DELETE","/api/interview-practice/sessions/"+ID,"InterviewPractice","delete","expectedRevision","expectedRevision"),
        n("GET","/api/career-explorer/saved","CareerExplorerSaved","getOwn"),large("PUT","/api/career-explorer/saved","CareerExplorerSaved","saveOwn"),q("DELETE","/api/career-explorer/saved","CareerExplorerSaved","deleteOwn","expectedRevision","expectedRevision"),
        n("GET","/api/copilot/plans","GuidedPlan","listOwn"),large("POST","/api/copilot/plans","GuidedPlan","createOwn"),large("PUT","/api/copilot/plans/"+ID,"GuidedPlan","editOwn"),q("DELETE","/api/copilot/plans/"+ID,"GuidedPlan","deleteOwn","expectedRevision","expectedRevision"),
        q("GET","/api/career-progress/current","LocalProgressObservation","currentOwn","purpose",""),n("GET","/api/career-progress/snapshots","LocalProgressObservation","listOwn"),j("POST","/api/career-progress/snapshots","LocalProgressObservation","createOwn"),q("DELETE","/api/career-progress/snapshots/"+ID,"LocalProgressObservation","deleteOwn","expectedRevision","expectedRevision"),
        n("GET","/api/professional-records/me","ProfessionalRecords","getOwn"),large("PUT","/api/professional-records/me","ProfessionalRecords","saveOwn"),q("DELETE","/api/professional-records/me","ProfessionalRecords","deleteOwn","expectedRevision","expectedRevision"),
        n("GET","/api/notifications/me","Notification","getOwn"),large("PUT","/api/notifications/me","Notification","updateOwn"),
        n("GET","/api/help-feedback/me","HelpFeedback","getOwn"),large("POST","/api/help-feedback/me","HelpFeedback","createOwn"),large("PUT","/api/help-feedback/me/"+ID,"HelpFeedback","editOwn"),q("DELETE","/api/help-feedback/me/"+ID,"HelpFeedback","deleteOwn","expectedRevision","expectedRevision"),
        n("GET","/api/resume-builder/draft","ResumeBuilder","getOwn"),large("PUT","/api/resume-builder/draft","ResumeBuilder","saveOwn"),q("DELETE","/api/resume-builder/draft","ResumeBuilder","deleteOwn","draftId,revision","draftId,revision"),
        pdf("/api/resumes/upload","Resume","uploadResume"),n("GET","/api/resumes/file","Resume","downloadOwnResume"),n("GET","/api/resumes/"+EMAIL,"Resume","getResume"),q("DELETE","/api/resumes/"+EMAIL,"Resume","deleteResume","expectedUploadedAt",""),
        n("GET","/api/resume-portfolio","ResumePortfolio","listOwn"),pdf("/api/resume-portfolio","ResumePortfolio","createOwn"),q("GET","/api/resume-portfolio/"+ID+"/review","ResumePortfolio","reviewOwn","targetRole",""),n("GET","/api/resume-portfolio/"+ID+"/file","ResumePortfolio","downloadOwn"),n("DELETE","/api/resume-portfolio/"+ID,"ResumePortfolio","deleteOwn"),
        large("POST","/api/resume-portfolio/refined","ResumePortfolio","createRefinedOwn"),n("GET","/api/resume-portfolio/"+ID+"/refined","ResumePortfolio","getRefinedOwn"),
        large("PUT","/api/resume-portfolio/"+ID+"/refined","ResumePortfolio","editRefinedOwn"),q("DELETE","/api/resume-portfolio/"+ID+"/refined","ResumePortfolio","deleteRefinedOwn","expectedRevision","expectedRevision"),
        q("GET","/api/resume-analysis/me","LocalResumeReview","getOwnReview","targetRole",""),empty("POST","/api/resume-analysis/me","LocalResumeReview","reanalyzeOwnReview","targetRole"),q("POST","/api/resume-analysis/preview/editable-saved","ResumePreview","editableSaved","recordId,revision","recordId,revision")
    );
    private HostedFullInviteGate(){}
    static int jsonCap(String controller,String method){return RULES.stream().filter(x->x.controller.equals(controller)&&x.method.equals(method)&&x.body==Body.JSON&&(providerFor(controller,method)==null||HostedFullProviderPolicy.supported(providerFor(controller,method)))).mapToInt(Rule::cap).max().orElse(0);}
    private static String providerFor(String controller,String method){if(controller.equals("CentralAiController")&&Set.of("preview","generate").contains(method))return "groq";if(controller.equals("PublicRepositoryEvidenceController"))return "github";if(Set.of("JobRecommendationController","InternshipController").contains(controller))return "jsearch";return null;}
    private static boolean aiHistory(String controller,String method){return controller.equals("CentralAiController")&&Set.of("status","results","delete").contains(method);}
    static boolean allowMethod(HostedBetaPolicy beta,String controller,String method){String provider=providerFor(controller,method);return beta.active()&&beta.full()&&(!aiHistory(controller,method)||beta.providerHistoryAvailable())&&(provider==null||beta.providerActive(provider))&&RULES.stream().anyMatch(x->x.controller.equals(controller)&&x.method.equals(method));}
    private static boolean validQuery(Rule rule,String raw){
        if(raw==null)return rule.required.isEmpty();
        if(raw.isEmpty()||raw.length()>1024)return false;
        try{
            Set<String> seen=new HashSet<>();
            for(String part:raw.split("&",-1)){
                int equals=part.indexOf('=');if(equals<=0)return false;
                String key=URLDecoder.decode(part.substring(0,equals),StandardCharsets.UTF_8),value=URLDecoder.decode(part.substring(equals+1),StandardCharsets.UTF_8);
                if(!rule.allowed.contains(key)||!seen.add(key)||value.length()>160||value.codePoints().anyMatch(Character::isISOControl))return false;
                if(Set.of("expectedRevision","revision").contains(key)&&!("revision".equals(key)&&"editableSaved".equals(rule.method))&&!value.matches("[0-9]{1,10}"))return false;
                if(Set.of("draftId","recordId").contains(key)&&!value.matches(ID))return false;
                if("slot".equals(key)&&!Set.of("SELECTED","SUBMITTED").contains(value))return false;
            }
            return seen.containsAll(rule.required);
        }catch(IllegalArgumentException malformed){return false;}
    }
    static boolean allowRequest(HostedBetaPolicy beta,HttpServletRequest req,HttpServletResponse res){
        res.setHeader("Cache-Control","no-store");
        if(!beta.active()||!beta.full()){res.setStatus(403);return false;}
        String path=req.getRequestURI(),verb=req.getMethod();
        if("GET".equals(verb)&&!path.startsWith("/api/")){
            if(Set.of("/beta","/index.html","/favicon.svg","/favicon-dark.svg","/favicon.ico","/icons.svg").contains(path)||path.startsWith("/assets/")||
               (!"/admin".equals(path)&&Arrays.asList(SpaRoutes.PUBLIC_PATHS).contains(path)&&!path.contains("{"))||path.matches("/project-intelligence/"+ID))return true;
        }
        Rule rule=RULES.stream().filter(x->x.verb.equals(verb)&&x.path.matcher(path).matches()).findFirst().orElse(null);
        if(rule==null||!validQuery(rule,req.getQueryString())){res.setStatus(403);return false;}
        String provider=providerFor(rule.controller,rule.method);
        if(aiHistory(rule.controller,rule.method)&&!beta.providerHistoryAvailable()){res.setStatus(403);return false;}
        if(provider!=null&&(!beta.providerActive(provider)||(!provider.equals("groq")&&!providerConsent(req,provider)))){res.setStatus(403);return false;}
        long length=req.getContentLengthLong();String mime=req.getContentType();
        if(rule.controller.equals("ResumePortfolioController")&&Set.of("createRefinedOwn","editRefinedOwn").contains(rule.method)&&!consent(req)){res.setStatus(400);return false;}
        if(rule.body==Body.JSON&&(length==0||length>rule.cap||mime==null||!mime.toLowerCase(Locale.ROOT).matches("application/json(?:;\\s*charset=utf-8)?"))){res.setStatus(400);return false;}
        if(rule.body==Body.MULTIPART&&(length==0||length>rule.cap||mime==null||!mime.toLowerCase(Locale.ROOT).startsWith("multipart/form-data;")||!consent(req))){res.setStatus(400);return false;}
        if(rule.body==Body.NONE&&(length>0||req.getHeader("Transfer-Encoding")!=null)){res.setStatus(400);return false;}
        if(rule.body==Body.EMPTY_JSON){
            if(length>rule.cap){res.setStatus(400);return false;}
            // These controllers have no @RequestBody. Only accept an empty object
            // from the ordinary axios client (or no body); no hidden form/query fields.
            try{
                byte[] bytes=req.getInputStream().readNBytes(rule.cap+1);
                if(bytes.length>rule.cap||(bytes.length>0&&(mime==null||!mime.toLowerCase(Locale.ROOT).matches("application/json(?:;\\s*charset=utf-8)?")||!"{}".equals(new String(bytes,StandardCharsets.UTF_8).strip())))){res.setStatus(400);return false;}
            }catch(java.io.IOException invalid){res.setStatus(400);return false;}
        }
        return true;
    }
    private static boolean providerConsent(HttpServletRequest request,String provider){var values=request.getHeaders("X-CareerOS-Provider-Consent");return values!=null&&values.hasMoreElements()&&provider.equals(values.nextElement())&&!values.hasMoreElements();}
    static boolean consent(HttpServletRequest request){
        var values=request.getHeaders(OWN_RESUME_HEADER);
        return values!=null&&values.hasMoreElements()&&"true".equals(values.nextElement())&&!values.hasMoreElements();
    }
}
