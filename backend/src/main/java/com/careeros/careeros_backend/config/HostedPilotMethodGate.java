package com.careeros.careeros_backend.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.util.Set;

/** Second independent closed-pilot gate, using resolved handler identity rather than raw URL. */
@Configuration
@ConditionalOnProperty(name="careeros.hosted-pilot.enabled",havingValue="true")
public class HostedPilotMethodGate implements WebMvcConfigurer {
    private static final Set<String> AUTH_CLOSED=Set.of("signup","requestVerification","confirmVerification","requestReset","confirmReset");
    private static final Set<String> OUTBOUND_CLOSED=Set.of("JobRecommendationController","InternshipController","PublicRepositoryEvidenceController");
    private final HostedValidationPolicy validation;
    private final HostedBetaPolicy beta;
    public HostedPilotMethodGate(){this.validation=HostedValidationPolicy.disabled();this.beta=HostedBetaPolicy.disabled();}
    @org.springframework.beans.factory.annotation.Autowired public HostedPilotMethodGate(org.springframework.core.env.Environment environment){this.validation=HostedValidationPolicy.from(environment);this.beta=HostedBetaPolicy.from(environment);}
    @Override public void addInterceptors(InterceptorRegistry registry){
        registry.addInterceptor(new HandlerInterceptor(){
            @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler){
                if(handler instanceof HandlerMethod m){
                    String controller=m.getBeanType().getSimpleName(),method=m.getMethod().getName();
                    if(beta.enabled()){
                        if(!(beta.full()?HostedFullInviteGate.allowMethod(beta,controller,method):HostedBetaGate.allowMethod(beta,controller,method)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invite-only beta method unavailable");
                        return true;
                    }
                    if(validation.enabled()){
                        if(!validation.accepts(req.getHeader(HostedValidationPolicy.HEADER))||!HostedValidationGate.allowMethod(validation,controller,method))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Temporary validation method unavailable");
                        return true;
                    }
                    if("AuthController".equals(controller)&&AUTH_CLOSED.contains(method)||
                        OUTBOUND_CLOSED.contains(controller)||"HelpFeedbackController".equals(controller)||"NotificationController".equals(controller)||"ProfessionalRecordsController".equals(controller)||"CareerExplorerSavedController".equals(controller)||"LocalProgressObservationController".equals(controller)||"GuidedPlanController".equals(controller)||"PrivacyController".equals(controller)||"ResumePreviewController".equals(controller)||"ResumePortfolioController".equals(controller)||"ResumeBuilderController".equals(controller)||"ApplicationResumeAssociationController".equals(controller)||"InterviewPracticeController".equals(controller)&&!"bank".equals(method)||"CentralAiController".equals(controller)&&!"status".equals(method)||
                        "ResumeController".equals(controller)&&"uploadResume".equals(method))
                        throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Closed synthetic hosted pilot: feature unavailable");
                }
                return true;
            }
        }).addPathPatterns("/api/**").order(-100);
    }
}
