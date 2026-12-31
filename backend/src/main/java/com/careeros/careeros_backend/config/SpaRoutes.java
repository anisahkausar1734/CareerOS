package com.careeros.careeros_backend.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** Explicit frontend paths only. Never use a wildcard that forwards API, admin APIs or unknown assets. */
@Controller
public class SpaRoutes {
    static final String[] PUBLIC_PATHS = {"/","/login","/healthz","/readyz","/register","/verify-email","/reset-password","/account-security","/settings","/notifications","/help-feedback","/projects","/project-intelligence","/project-intelligence/{projectId}","/dashboard","/profile","/profile/edit","/profile-setup","/skill-gap","/roadmap","/resources","/resume-refinement","/resume-center","/resume","/resume-analysis","/ats","/interview","/interview-prep","/interview-questions","/interview-report","/copilot","/career-explorer","/admin","/application-tracker","/progress","/internship-analyzer","/jobs","/internships","/career-intelligence","/ai-mentor","/mentor","/company-readiness"};
    @GetMapping({"/","/register","/verify-email","/reset-password","/account-security","/settings","/notifications","/help-feedback","/projects","/project-intelligence","/project-intelligence/{projectId}","/dashboard","/profile","/profile/edit","/profile-setup","/skill-gap","/roadmap","/resources","/resume-refinement","/resume-center","/resume","/resume-analysis","/ats","/interview","/interview-prep","/interview-questions","/interview-report","/copilot","/career-explorer","/admin","/application-tracker","/progress","/internship-analyzer","/jobs","/internships","/career-intelligence","/ai-mentor","/mentor","/company-readiness"})
    public String app(){return "forward:/index.html";}
    @GetMapping("/beta") public String beta(){return "forward:/index.html";}
    @GetMapping("/hosted-validation") public String hostedValidation(){return "forward:/index.html";}
    @GetMapping("/login") public String login(){return "redirect:/";}
    @GetMapping("/healthz") @ResponseBody public org.springframework.http.ResponseEntity<String> health(){return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body("ok");}
}
