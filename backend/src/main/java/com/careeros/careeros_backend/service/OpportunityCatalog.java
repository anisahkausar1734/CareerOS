package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import org.springframework.http.HttpStatus;
import java.util.*;

/** Only curated, generic public role/location terms may leave CareerOS. */
public final class OpportunityCatalog {
    public static final List<String> ROLES = List.of("Software Engineer","Software Developer","Backend Engineer","Frontend Engineer","Full-stack Engineer","AI/ML Engineer","AI Engineer","Machine Learning Engineer","Data Scientist","Data Analyst","Data Engineer","DevOps Engineer","Cloud Engineer","Cybersecurity Engineer","Mobile Engineer","Java Developer","Java Intern","Python Developer","C++ Developer","React Developer","QA Engineer","UI/UX Designer",
        "Mechanical Engineer","Civil Engineer","Electrical Engineer","Electronics Engineer","Embedded Systems Engineer","VLSI Engineer","Instrumentation Engineer",
        "Automotive Engineer","Aerospace Engineer","Manufacturing Engineer","Production Engineer","Quality Engineer","Chemical Engineer","Process Engineer",
        "Structural Engineer","Environmental Engineer","Robotics Engineer","Mechatronics Engineer","Power Systems Engineer","Renewable Energy Engineer",
        "Materials Engineer","Biomedical Engineer","Biotechnology Engineer","Industrial Engineer","Design Engineer","CAD Engineer","Construction Engineer","Site Engineer","Survey Engineer","Research Assistant");
    public static final List<String> CITIES = List.of("India","Visakhapatnam","Hyderabad","Bengaluru","Chennai","Pune","Mumbai","Delhi","New Delhi","Noida","Gurugram","Kolkata","Ahmedabad","Kochi","Vijayawada","Bhubaneswar","Coimbatore","Indore","Jaipur","Lucknow","Chandigarh","Thiruvananthapuram");
    private OpportunityCatalog() {}
    public static String role(String input) { return select(input,ROLES,"software developer","role"); }
    public static String city(String input) { return select(input,CITIES,"india","location"); }
    private static String select(String input,List<String> choices,String fallback,String field) {
        if (input==null||input.isBlank()) return fallback;
        String key=input.strip().toLowerCase(Locale.ROOT);
        return choices.stream().map(s->s.toLowerCase(Locale.ROOT)).filter(key::equals).findFirst()
            .orElseThrow(()->new JSearchException(HttpStatus.BAD_REQUEST,"Choose a listed generic "+field+". No arbitrary profile text or personal details can be sent."));
    }
    public static Optional<String> recognizedRole(String profileRole) {
        return RoleSkillRubric.resolve(profileRole).map(RoleSkillRubric.Role::label).filter(ROLES::contains)
            .or(()->ROLES.stream().filter(r->r.equalsIgnoreCase(profileRole == null ? "" : profileRole.strip())).findFirst());
    }
    public static String suggestedRole(String profileRole) {
        return recognizedRole(profileRole).orElse("Software Engineer");
    }
    public static boolean matchesCity(String requested,String city,String location) {
        String s=(city+" "+location).toLowerCase(Locale.ROOT);
        List<String> terms=switch(requested) {
            case "bengaluru" -> List.of("bengaluru","bangalore");
            case "visakhapatnam" -> List.of("visakhapatnam","vizag");
            case "gurugram" -> List.of("gurugram","gurgaon");
            case "kochi" -> List.of("kochi","cochin");
            case "thiruvananthapuram" -> List.of("thiruvananthapuram","trivandrum");
            default -> List.of(requested);
        };
        return terms.stream().anyMatch(t->java.util.regex.Pattern.compile("(?<![\\p{L}\\p{N}])"+java.util.regex.Pattern.quote(t)+"(?![\\p{L}\\p{N}])").matcher(s).find());
    }
}
