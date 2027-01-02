package com.careeros.careeros_backend.service;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import com.careeros.careeros_backend.service.LocalResumeReviewService.DocumentEvidence;

/** Bounded, deterministic literal wording cues across curated student skills.
 * Never returns snippets, inferred qualifications, arbitrary request terms,
 * synonym/group matches, raw extracted text or employer ATS evidence. */
final class LiteralResumeEvidence {
    private LiteralResumeEvidence(){}
    static final String VERSION="literal-skills-v1";
    static final int MAX_TERMS=180;
    private static final int MAX_NORMALIZED_CHARS=200000;
    private static final List<String> LABELS=List.of(
        "C++", "C#", "Java", "Python", "JavaScript", "TypeScript", "Kotlin",
        "Swift", "Rust", "MATLAB", "HTML", "CSS", "React", "Angular",
        "Vue", "Node.js", "Express", "Spring Boot", "Django", "Flask", "FastAPI",
        ".NET", "REST APIs", "GraphQL", "SQL", "MySQL", "PostgreSQL", "MongoDB",
        "SQLite", "Redis", "Git", "GitHub", "Linux", "Bash", "Docker",
        "Kubernetes", "AWS", "Azure", "Google Cloud", "CI/CD", "Unit testing", "Debugging",
        "Data Structures", "Algorithms", "Object-Oriented Programming", "Operating Systems", "Computer Networks", "Database Management", "Cybersecurity",
        "Network Security", "Machine Learning", "Deep Learning", "Computer Vision", "OpenCV", "PyTorch", "TensorFlow",
        "Scikit-learn", "Pandas", "NumPy", "Data Analysis", "Data Visualization", "Statistics", "Probability",
        "Excel", "Power BI", "Tableau", "Figma", "UI Design", "UX Research", "Accessibility",
        "Technical Writing", "Communication", "Public Speaking", "Presentation", "Teamwork", "Project Management", "Research",
        "Problem Solving", "Critical Thinking", "CAD", "AutoCAD", "SolidWorks", "CATIA", "ANSYS",
        "Finite Element Analysis", "Engineering Drawing", "Thermodynamics", "Fluid Mechanics", "Structural Analysis", "Surveying", "Building Information Modeling",
        "Revit", "Civil Engineering", "Geotechnical Engineering", "Electrical Circuits", "Digital Electronics", "Analog Electronics", "Embedded Systems",
        "Microcontrollers", "Arduino", "Raspberry Pi", "Verilog", "VHDL", "PCB Design", "Control Systems",
        "Signal Processing", "Robotics", "PLC", "Instrumentation", "Power Systems", "Renewable Energy", "Chemical Engineering",
        "Process Design", "Laboratory Safety", "Quality Control", "Manufacturing", "Supply Chain", "Accounting", "Market Research",
        "Economics", "Product Management", "Design Thinking", "Documentation", "Relational databases", "DSA", "Testing",
        "Authentication", "Authorization", "System design", "Cloud fundamentals", "Data preprocessing", "Model evaluation", "Feature engineering",
        "Model deployment", "Build & deployment", "Responsive design", "Web performance", "OOP", "Experimentation", "Reproducibility",
        "Spreadsheets", "BI dashboards", "Data quality", "Data modeling", "Data pipelines", "Distributed data processing", "Workflow orchestration",
        "Networking", "Automation scripting", "Infrastructure as code", "Observability", "Security fundamentals", "Threat modeling", "Web security",
        "Incident response", "Cryptography fundamentals", "Mobile UI", "Mobile persistence", "ASP.NET", "Dart", "Android",
        "iOS", "Flutter", "React Native", "REST API", "JUnit", "pytest", "ETL",
        "Terraform", "Jenkins", "GitHub Actions", "Apache Spark", "Apache Airflow", "Vercel", "Netlify",
        "PowerShell", "TCP/IP", "OWASP"
    );
    // Contact URL/email substrings are not a skill wording cue. Mask only
    // recognizable contact tokens, not arbitrary dotted technology names.
    private static final Pattern CONTACT_TOKENS=Pattern.compile(
        "(?Ui)(?:\\b(?:https?://|www\\.)[^\\s<>]+|\\b(?:github\\.com|linkedin\\.com)/[^\\s<>]+|(?<![\\p{L}\\p{N}._%+\\-])[\\p{L}\\p{N}._%+\\-]{1,64}@[\\p{L}\\p{N}.-]{1,253}\\.[\\p{L}]{2,63}(?![\\p{L}\\p{N}]))");
    private record Matcher(String label,Pattern pattern){}
    private static final List<Matcher> MATCHERS=LABELS.stream().map(label->new Matcher(label,
        Pattern.compile("(?<![\\p{L}\\p{N}_+#])"+Pattern.quote(normalize(label))+"(?![\\p{L}\\p{N}_+#])"))).toList();
    static {
        if(LABELS.size()>MAX_TERMS||LABELS.stream().map(LiteralResumeEvidence::normalize).distinct().count()!=LABELS.size())
            throw new IllegalStateException("Invalid literal resume catalog");
    }
    private static String normalize(String text){
        return Normalizer.normalize(text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("(?U)\\s+"," ");
    }
    static String maskContactTokens(String text){return CONTACT_TOKENS.matcher(text).replaceAll("|");}
    /** Positive catalog wording only, within an already bounded caller-selected text block. */
    static List<String> observedLabels(String source){
        if(source==null||source.length()>ResumeService.MAX_EXTRACTED_CHARS||!ResumeService.usableText(source))return List.of();
        String prepared=normalize(source);
        if(prepared.length()>MAX_NORMALIZED_CHARS)return List.of();
        String masked=maskContactTokens(prepared);
        return MATCHERS.stream().filter(m->m.pattern().matcher(masked).find()).map(Matcher::label).toList();
    }
    static LocalResumeReviewService.CatalogEvidence inspect(String source,DocumentEvidence evidence){
        boolean usable=evidence!=null&&Boolean.TRUE.equals(evidence.hasPdf())&&source!=null&&source.length()<=ResumeService.MAX_EXTRACTED_CHARS&&ResumeService.usableText(source);
        String coverage="UNAVAILABLE";
        if(usable){
            Integer pages=evidence.pageCount(),readable=evidence.pagesWithUsableText();
            if(pages!=null&&readable!=null&&pages>=1&&pages<=10&&readable>=1&&readable<=pages)
                coverage=readable.equals(pages)?"COMPLETE":"PARTIAL";
            else coverage="UNKNOWN";
        }
        // COMPLETE means every page yielded letter-containing text, not OCR
        // or a guarantee that every image, heading or layout field was read.
        String prepared=usable?normalize(source):"";
        // NFKC may expand unusual characters. Do not scan an unexpectedly
        // expanded string, nor assert negative evidence from a truncated scan.
        boolean scanned=usable&&prepared.length()<=MAX_NORMALIZED_CHARS;
        if(usable&&!scanned)coverage="UNKNOWN";
        String normalized=scanned?CONTACT_TOKENS.matcher(prepared).replaceAll("|"):"";
        boolean negativeKnown=scanned&&coverage.equals("COMPLETE");
        List<LocalResumeReviewService.CatalogTerm> terms=MATCHERS.stream()
            .map(m->new LocalResumeReviewService.CatalogTerm(m.label(),scanned&&m.pattern().matcher(normalized).find()?"OBSERVED":negativeKnown?"NOT_DETECTED":"NOT_ASSESSED")).toList();
        return new LocalResumeReviewService.CatalogEvidence(VERSION,coverage,terms);
    }
}
