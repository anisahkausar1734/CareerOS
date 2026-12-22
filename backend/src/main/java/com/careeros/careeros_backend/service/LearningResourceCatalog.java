package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.LearningResourceResponse.Link;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Static, public curriculum vocabulary only. Never search from student-entered text. */
final class LearningResourceCatalog {
    static final String PROJECT = "Build a role-relevant project";
    static final String REVIEW = "Review and demonstrate your work";
    private static final Map<String,List<Link>> DOCS = new HashMap<>();
    private static final Set<String> TOPICS = new HashSet<>();
    static {
        for(String name:RoleSkillRubric.supportedRoles()) RoleSkillRubric.resolve(name).ifPresent(role->{
            role.foundation().forEach(r->TOPICS.add(r.label()));
            role.later().forEach(r->TOPICS.add(r.label()));
        });
        TOPICS.addAll(List.of("Git","Python","DSA",PROJECT,REVIEW));
        Link python=link("Official Python tutorial","https://docs.python.org/3/tutorial/");
        Link java=link("Dev.java learning guides","https://dev.java/learn/");
        Link git=link("Pro Git (Git project)","https://git-scm.com/book/en/v2");
        Link postgres=link("PostgreSQL SQL tutorial","https://www.postgresql.org/docs/current/tutorial.html");
        Link web=link("MDN web development curriculum","https://developer.mozilla.org/en-US/docs/Learn_web_development");
        Link react=link("Learn React","https://react.dev/learn");
        Link spring=link("Spring developer guides","https://spring.io/guides/");
        Link ml=link("Google ML Crash Course","https://developers.google.com/machine-learning/crash-course/");
        Link sklearn=link("scikit-learn user guide","https://scikit-learn.org/stable/user_guide.html");
        Link pandas=link("pandas user guide","https://pandas.pydata.org/docs/user_guide/index.html");
        Link docker=link("Docker Learn","https://docs.docker.com/learn/");
        Link owasp=link("OWASP Cheat Sheet Series","https://cheatsheetseries.owasp.org/");
        put(List.of(git),"Git",PROJECT,REVIEW,"Reproducibility");
        put(List.of(python),"Python");
        put(List.of(java),"OOP");
        put(List.of(java,python),"Backend language/runtime (Java/Python/Go/C#/Node.js)","Backend language/runtime (Java/Python/Node.js/Go/C#)","Programming language (Java/Python/C++/C#/Go/JavaScript)","Data language (Python or R)");
        put(List.of(link("Virginia Tech OpenDSA","https://opendsa-server.cs.vt.edu/")),"DSA");
        put(List.of(postgres),"SQL","Relational databases","Data modeling");
        put(List.of(web),"HTML","CSS","JavaScript","Responsive design","Accessibility","Web performance");
        put(List.of(react,web),"Frontend framework (React/Vue/Angular)");
        put(List.of(link("TypeScript handbook","https://www.typescriptlang.org/docs/handbook/intro.html")),"TypeScript");
        put(List.of(spring),"Backend framework","Backend framework (Spring Boot/Django/FastAPI/Express/ASP.NET)","REST APIs","Testing");
        put(List.of(link("MDN HTTP guide","https://developer.mozilla.org/en-US/docs/Web/HTTP")),"Networking");
        put(List.of(ml),"Machine learning","Deep learning","Feature engineering","Model deployment");
        put(List.of(sklearn),"scikit-learn","Model evaluation");
        put(List.of(link("OpenStax Introductory Statistics","https://openstax.org/details/books/introductory-statistics-2e")),"Statistics","Experimentation");
        put(List.of(pandas),"Data preprocessing","Data quality","Data pipelines");
        put(List.of(link("Matplotlib tutorials","https://matplotlib.org/stable/tutorials/index.html")),"Data visualization");
        put(List.of(docker),"Docker","Build & deployment");
        put(List.of(link("Kubernetes tutorials","https://kubernetes.io/docs/tutorials/")),"Kubernetes");
        put(List.of(link("GitHub Actions documentation","https://docs.github.com/en/actions")),"CI/CD");
        put(List.of(link("Airflow tutorials","https://airflow.apache.org/docs/apache-airflow/stable/tutorial/index.html")),"Workflow orchestration");
        put(List.of(link("Apache Spark quick start","https://spark.apache.org/docs/latest/quick-start.html")),"Distributed data processing");
        put(List.of(link("OpenTelemetry documentation","https://opentelemetry.io/docs/")),"Observability");
        put(List.of(owasp),"Security fundamentals","Authentication & authorization","Threat modeling","Web security","Cryptography fundamentals");
        put(List.of(link("Android development training","https://developer.android.com/courses")),"Mobile language (Kotlin/Swift/Dart/JavaScript/Java)","Mobile platform (Android/iOS/Flutter/React Native)","Mobile UI","Mobile persistence");
    }
    private LearningResourceCatalog(){}
    private static Link link(String label,String url){return new Link(label,url);}
    private static void put(List<Link> links,String... topics){for(String topic:topics)DOCS.put(topic,links);}
    static boolean known(String topic){return TOPICS.contains(topic);}
    static List<Link> documentation(String topic){return known(topic)?DOCS.getOrDefault(topic,List.of()):List.of();}
    static String youtubeSearch(String topic){
        if(!known(topic)) return null;
        String query = switch(topic){
            case PROJECT -> "software engineering project planning testing README tutorial";
            case REVIEW -> "explain software engineering project code review tutorial";
            case "DSA" -> "data structures and algorithms beginner tutorial";
            default -> topic+" beginner practical tutorial";
        };
        return "https://www.youtube.com/results?search_query="+URLEncoder.encode(query,StandardCharsets.UTF_8);
    }
}
