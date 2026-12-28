package com.careeros.careeros_backend.service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXParseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Strictly bounded data parsers. Emit only fixed, recognized dependency labels and approved paths.
 * Never execute build files, follow imports, resolve versions, or expose raw file content. */
final class PublicManifestInspector {
    static final int MAX_BYTES=48*1024;
    static final List<String> PATHS=List.of("pom.xml","package.json","pyproject.toml","requirements.txt",
            "backend/pom.xml","frontend/package.json","backend/requirements.txt","server/pom.xml",
            "client/package.json","server/package.json","server/requirements.txt","app/pom.xml",
            "app/package.json","app/requirements.txt","frontend/pom.xml","backend/package.json",
            "frontend/requirements.txt","client/pom.xml","client/requirements.txt",
            "backend/pyproject.toml","server/pyproject.toml","app/pyproject.toml",
            "frontend/pyproject.toml","client/pyproject.toml");
    static boolean allowed(String path){return PATHS.contains(path);}
    private static final Map<String,String> MAVEN=Map.ofEntries(
        Map.entry("org.springframework.boot:spring-boot-starter-parent","Spring Boot parent"),
        Map.entry("org.springframework.boot:spring-boot-starter-web","Spring Boot Web / MVC starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-webmvc","Spring Boot Web / MVC starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-webflux","Spring Boot WebFlux starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-data-jpa","Spring Data JPA starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-data-jdbc","Spring Data JDBC starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-data-mongodb","Spring Data MongoDB starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-jdbc","Spring JDBC starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-thymeleaf","Thymeleaf template starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-validation","Bean validation starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-security","Spring Security starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-actuator","Spring Boot Actuator starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-cache","Spring Boot Cache starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-test","Spring Boot test starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-webmvc-test","Spring Boot MVC test starter"),
        Map.entry("org.springframework.boot:spring-boot-starter-data-jpa-test","Spring Boot JPA test starter"),
        Map.entry("org.springframework.security:spring-security-test","Spring Security Test"),
        Map.entry("org.springframework:spring-webmvc","Spring MVC"),
        Map.entry("org.thymeleaf:thymeleaf","Thymeleaf"),
        Map.entry("org.hibernate.orm:hibernate-core","Hibernate ORM"),
        Map.entry("org.junit.jupiter:junit-jupiter","JUnit Jupiter"),
        Map.entry("org.junit.jupiter:junit-jupiter-api","JUnit Jupiter API"),
        Map.entry("org.mockito:mockito-core","Mockito"),
        Map.entry("org.testcontainers:testcontainers","Testcontainers"),
        Map.entry("org.testcontainers:junit-jupiter","Testcontainers JUnit"),
        Map.entry("com.h2database:h2","H2 database"),
        Map.entry("org.postgresql:postgresql","PostgreSQL JDBC driver"),
        Map.entry("com.mysql:mysql-connector-j","MySQL JDBC driver"),
        Map.entry("org.flywaydb:flyway-core","Flyway database migration"),
        Map.entry("org.liquibase:liquibase-core","Liquibase database migration"),
        Map.entry("org.projectlombok:lombok","Lombok")
    );
    private static final Map<String,String> NODE=Map.ofEntries(
        Map.entry("react","React"),Map.entry("react-dom","React DOM"),Map.entry("next","Next.js"),
        Map.entry("vue","Vue"),Map.entry("@angular/core","Angular"),Map.entry("svelte","Svelte"),
        Map.entry("vite","Vite"),Map.entry("typescript","TypeScript"),Map.entry("express","Express"),
        Map.entry("fastify","Fastify"),Map.entry("@nestjs/core","NestJS"),Map.entry("axios","Axios"),
        Map.entry("mongoose","Mongoose"),Map.entry("mongodb","MongoDB driver"),Map.entry("pg","PostgreSQL driver"),
        Map.entry("prisma","Prisma"),Map.entry("sequelize","Sequelize"),Map.entry("zod","Zod"),
        Map.entry("jest","Jest"),Map.entry("vitest","Vitest"),Map.entry("@playwright/test","Playwright test"),
        Map.entry("cypress","Cypress"),Map.entry("@testing-library/react","React Testing Library"),
        Map.entry("eslint","ESLint"),Map.entry("prettier","Prettier"),Map.entry("tailwindcss","Tailwind CSS")
    );
    private static final Map<String,String> PY=Map.ofEntries(
        Map.entry("numpy","NumPy"),Map.entry("pandas","pandas"),Map.entry("scikit-learn","scikit-learn"),
        Map.entry("torch","PyTorch"),Map.entry("torchvision","torchvision"),Map.entry("tensorflow","TensorFlow"),
        Map.entry("opencv-python","OpenCV Python"),Map.entry("ultralytics","Ultralytics"),
        Map.entry("matplotlib","Matplotlib"),Map.entry("seaborn","seaborn"),Map.entry("fastapi","FastAPI"),
        Map.entry("flask","Flask"),Map.entry("django","Django"),Map.entry("pydantic","Pydantic"),
        Map.entry("sqlalchemy","SQLAlchemy"),Map.entry("sqlmodel","SQLModel"),Map.entry("alembic","Alembic"),
        Map.entry("httpx","HTTPX"),Map.entry("uvicorn","Uvicorn"),Map.entry("starlette","Starlette"),
        Map.entry("pydantic-settings","Pydantic Settings"),Map.entry("psycopg","Psycopg"),Map.entry("asyncpg","asyncpg"),
        Map.entry("psycopg2","Psycopg2"),Map.entry("passlib","Passlib"),Map.entry("python-jose","python-jose"),Map.entry("cryptography","cryptography"),Map.entry("pytest-asyncio","pytest-asyncio"),
        Map.entry("pytest-cov","pytest-cov"),Map.entry("prometheus-client","Prometheus client"),
        Map.entry("prometheus-fastapi-instrumentator","Prometheus FastAPI instrumentator"),
        Map.entry("opentelemetry-api","OpenTelemetry API"),Map.entry("opentelemetry-sdk","OpenTelemetry SDK"),
        Map.entry("opentelemetry-instrumentation-fastapi","OpenTelemetry FastAPI instrumentation"),
        Map.entry("opentelemetry-instrumentation-logging","OpenTelemetry logging instrumentation"),
        Map.entry("opentelemetry-instrumentation-sqlalchemy","OpenTelemetry SQLAlchemy instrumentation"),
        Map.entry("opentelemetry-exporter-otlp","OpenTelemetry OTLP exporter"),Map.entry("sentry-sdk","Sentry SDK"),
        Map.entry("structlog","structlog"),Map.entry("loguru","Loguru"),
        Map.entry("pytest","pytest"),Map.entry("ruff","Ruff"),
        Map.entry("black","Black"),Map.entry("jupyter","Jupyter"),Map.entry("streamlit","Streamlit")
    );
    private static final Pattern REQUIREMENT=Pattern.compile("(?i)^([a-z0-9][a-z0-9._-]{0,79})(?:\\[[a-z0-9_,.-]+\\])?\\s*(?:(?:[<>=!~]{1,3}\\s*[a-z0-9.*+_-]+)(?:\\s*,\\s*[<>=!~]{1,3}\\s*[a-z0-9.*+_-]+)*)?\\s*$");
    record Inspection(List<String> signals,boolean complete){}
    static List<String> inspect(String path,byte[] content,ObjectMapper mapper) throws Exception {
        return inspectDetailed(path,content,mapper).signals();
    }
    static Inspection inspectDetailed(String path,byte[] content,ObjectMapper mapper) throws Exception {
        if(!allowed(path)||content==null||content.length==0||content.length>MAX_BYTES)throw new IllegalArgumentException("Unsupported public manifest");
        Set<String> recognized=new LinkedHashSet<>();
        boolean complete=true;
        if(path.endsWith("pom.xml"))maven(content,recognized);
        else if(path.endsWith("package.json"))node(content,mapper,recognized);
        else if(path.endsWith("requirements.txt"))python(content,recognized);
        else if(path.endsWith("pyproject.toml"))complete=pyproject(content,recognized);
        // Fixed labels + fixed allowlisted path, never versions, raw identifiers, values or source.
        return new Inspection(recognized.stream().limit(48).map(label->label+" — "+path).toList(),complete&&recognized.size()<=48);
    }
    private static void maven(byte[] content,Set<String> out) throws Exception {
        var f=DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);f.setXIncludeAware(false);f.setExpandEntityReferences(false);
        f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        f.setFeature("http://xml.org/sax/features/external-general-entities",false);
        f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
        f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
        var builder=f.newDocumentBuilder();
        // Default parser error handlers can print untrusted snippets. Never log them.
        builder.setErrorHandler(new ErrorHandler(){
            public void warning(SAXParseException e)throws SAXParseException{throw e;}
            public void error(SAXParseException e)throws SAXParseException{throw e;}
            public void fatalError(SAXParseException e)throws SAXParseException{throw e;}
        });
        Element project=builder.parse(new ByteArrayInputStream(content)).getDocumentElement();
        if(!"project".equals(project.getLocalName()))throw new IllegalArgumentException("Not a POM");
        addMaven(child(project,"parent"),out);
        Element dependencies=child(project,"dependencies");
        if(dependencies!=null)for(Node n=dependencies.getFirstChild();n!=null;n=n.getNextSibling())
            if(n instanceof Element e&&"dependency".equals(e.getLocalName()))addMaven(e,out);
        // No parent fetching, profiles, plugin execution or dependencyManagement expansion.
    }
    private static Element child(Element e,String name){
        if(e==null)return null;
        for(Node n=e.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof Element a&&name.equals(a.getLocalName()))return a;
        return null;
    }
    private static String text(Element e,String name){Element a=child(e,name);return a==null?"":a.getTextContent().strip();}
    private static void addMaven(Element e,Set<String> out){
        if(e==null)return;
        String group=text(e,"groupId"),artifact=text(e,"artifactId");
        if(group.length()>150||artifact.length()>150)return;
        String label=MAVEN.get(group+":"+artifact);if(label!=null)out.add(label);
    }
    private static void node(byte[] content,ObjectMapper mapper,Set<String> out) throws Exception {
        JsonNode root=mapper.readTree(content);
        if(root==null||!root.isObject())throw new IllegalArgumentException("Not package JSON");
        for(String section:List.of("dependencies","devDependencies","peerDependencies","optionalDependencies")){
            JsonNode deps=root.path(section);if(!deps.isObject())continue;
            for(var entry:NODE.entrySet())if(deps.path(entry.getKey()).isString())out.add(entry.getValue());
        }
    }
    private static void python(byte[] content,Set<String> out){
        for(String raw:new String(content,StandardCharsets.UTF_8).split("\\R",1000)){
            String line=raw.strip();if(line.length()>400||line.startsWith("#"))continue;
            // Skip include directives, URLs, environment markers and arbitrary values.
            var m=REQUIREMENT.matcher(line);if(!m.matches())continue;
            String label=PY.get(m.group(1).toLowerCase(Locale.ROOT).replace('_','-'));if(label!=null)out.add(label);
        }
    }

    private static final Pattern POETRY_VERSION=Pattern.compile("(?i)^(?:\\*|[~^<>=!]{0,3}\\s*[0-9][a-z0-9.*+_-]*)(?:\\s*,\\s*[~^<>=!]{0,3}\\s*[0-9][a-z0-9.*+_-]*)*$");
    private static IllegalArgumentException unsupportedToml(){
        return new IllegalArgumentException("Unsupported public Python dependency manifest");
    }
    private static String normalizedPythonName(String name){
        return name.toLowerCase(Locale.ROOT).replaceAll("[-_.]+","-");
    }
    private static void addPythonLabel(String name,Set<String> out){
        String label=PY.get(normalizedPythonName(name));if(label!=null)out.add(label);
    }
    private static boolean pyproject(byte[] content,Set<String> out) throws Exception {
        // Decode invalid UTF-8 as an unreadable manifest, not replacement-character package names.
        String text=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(content)).toString();
        var parser=new BoundedToml(text,out);parser.parse();return parser.complete;
    }
    private static final Pattern PAREN_REQUIREMENT=Pattern.compile("(?i)^([a-z0-9][a-z0-9._-]{0,79}(?:\\[[a-z0-9_,.-]+\\])?)\\s*\\(([^()]{1,300})\\)$");
    private static boolean pepDependencies(Object value,Set<String> out){
        if(!(value instanceof List<?> list)||list.size()>500)return false;
        boolean complete=true;
        for(Object item:list){
            if(!(item instanceof String declaration)||declaration.length()>400){complete=false;continue;}
            String requirement=declaration.strip();
            var parens=PAREN_REQUIREMENT.matcher(requirement);
            if(parens.matches())requirement=parens.group(1)+parens.group(2);
            var match=REQUIREMENT.matcher(requirement);
            // Do not guess dynamic, URL/path, marker or unsupported declarations.
            if(!match.matches()){complete=false;continue;}
            addPythonLabel(match.group(1),out);
        }
        return complete;
    }
    private static boolean poetryDependency(String key,Object value,Set<String> out){
        if(!key.matches("(?i)[a-z0-9][a-z0-9._-]{0,79}"))return false;
        if(value instanceof Map<?,?> table){
            // Version-based declaration only. No git/path/url/source lookups or evaluation.
            for(Object field:table.keySet())
                if(!Set.of("version","extras","optional","python","platform","markers","allow-prereleases").contains(field))
                    return false;
            Object extras=table.get("extras");
            if(extras!=null&&(!(extras instanceof List<?> list)||list.stream().anyMatch(x->!(x instanceof String))))
                return false;
            value=table.get("version");
        }
        if(!(value instanceof String version)||version.length()>200||!POETRY_VERSION.matcher(version.strip()).matches())
            return false;
        if(!normalizedPythonName(key).equals("python"))addPythonLabel(key,out);
        return true;
    }
    private static boolean groupTable(Object value,Set<String> out,boolean poetry){
        if(!(value instanceof Map<?,?> map)||map.size()>500)return false;
        boolean complete=true;
        for(var entry:map.entrySet()){
            if(!(entry.getKey() instanceof String key)){complete=false;continue;}
            if(poetry)complete=poetryDependency(key,entry.getValue(),out)&&complete;
            else complete=pepDependencies(entry.getValue(),out)&&complete;
        }
        return complete;
    }

    /** Small bounded TOML reader, not a general TOML evaluator. Consume irrelevant
     * strings/comments/arrays/tables lexically so declarations cannot be smuggled
     * inside descriptions. For dependency-bearing tables accept only literal,
     * explicitly supported structures. Exceptions never contain source text. */
    private static final class BoundedToml {
        private static final Object UNSUPPORTED_LITERAL=new Object();
        private final String text;
        private final Set<String> out;
        private final Set<List<String>> seenTables=new HashSet<>();
        private final Set<List<String>> dependencyKeys=new HashSet<>();
        private List<String> section=List.of();
        private int pos,items;
        private boolean complete=true;
        BoundedToml(String text,Set<String> out){this.text=text;this.out=out;}
        void parse(){
            while(true){
                space(true);if(end())return;
                tick();
                if(peek('['))header();
                else {
                    List<String> key=key();space(false);expect('=');
                    Object value=value(0);
                    declaration(join(section,key),value);
                }
                space(false);if(!end()&&!peek('\n')&&!peek('\r'))throw unsupportedToml();
            }
        }
        private static List<String> join(List<String> left,List<String> right){
            List<String> result=new ArrayList<>(left);result.addAll(right);return List.copyOf(result);
        }
        private static boolean prefix(List<String> parts,String... prefix){
            return parts.size()>=prefix.length&&parts.subList(0,prefix.length).equals(List.of(prefix));
        }
        private static boolean exact(List<String> p,String... s){return p.equals(List.of(s));}
        private static boolean poetryTable(List<String> p){
            return exact(p,"tool","poetry","dependencies")||exact(p,"tool","poetry","dev-dependencies")
                ||(p.size()==5&&prefix(p,"tool","poetry","group")&&p.get(4).equals("dependencies"));
        }
        private static boolean dependencyTable(List<String> p){
            return prefix(p,"project","dependencies")||prefix(p,"project","optional-dependencies")
                ||prefix(p,"project","dynamic")||prefix(p,"dependency-groups")
                ||poetryTable(p)||(p.size()>3&&prefix(p,"tool","poetry","dependencies"))
                ||(p.size()>3&&prefix(p,"tool","poetry","dev-dependencies"))
                ||(p.size()>5&&prefix(p,"tool","poetry","group")&&p.get(4).equals("dependencies"));
        }
        private void declaration(List<String> p,Object value){
            if(!dependencyTable(p))return;
            if(!dependencyKeys.add(p))throw unsupportedToml();
            if(exact(p,"project","dependencies"))complete=pepDependencies(value,out)&&complete;
            else if(exact(p,"project","dynamic")){
                if(!(value instanceof List<?> fields)){complete=false;return;}
                for(Object field:fields)
                    if(!(field instanceof String name)||name.equals("dependencies")||name.equals("optional-dependencies"))
                        complete=false;
            }else if(exact(p,"project","optional-dependencies")||exact(p,"dependency-groups"))
                complete=groupTable(value,out,false)&&complete;
            else if((p.size()==3&&prefix(p,"project","optional-dependencies"))||
                    (p.size()==2&&prefix(p,"dependency-groups")))complete=pepDependencies(value,out)&&complete;
            else if(poetryTable(p))complete=groupTable(value,out,true)&&complete;
            else if(p.size()>1&&poetryTable(p.subList(0,p.size()-1)))
                complete=poetryDependency(p.get(p.size()-1),value,out)&&complete;
            else complete=false;
        }
        private void header(){
            expect('[');boolean repeated=peek('[');if(repeated)pos++;
            section=key();space(false);expect(']');if(repeated)expect(']');
            if(dependencyTable(section)&&!(exact(section,"project","optional-dependencies")
                    ||exact(section,"dependency-groups")||poetryTable(section)))throw unsupportedToml();
            if(repeated&&dependencyTable(section))throw unsupportedToml();
            if(!repeated&&!seenTables.add(section))throw unsupportedToml();
        }
        private List<String> key(){
            List<String> parts=new ArrayList<>();
            while(true){
                space(false);String part;
                if(peek('"')||peek('\'')){
                    Object literal=string();if(!(literal instanceof String name)||name.isEmpty())throw unsupportedToml();
                    part=name;
                }else{
                    int start=pos;
                    while(!end()&&((text.charAt(pos)>='a'&&text.charAt(pos)<='z')
                        ||(text.charAt(pos)>='A'&&text.charAt(pos)<='Z')
                        ||(text.charAt(pos)>='0'&&text.charAt(pos)<='9')
                        ||text.charAt(pos)=='_'||text.charAt(pos)=='-'))pos++;
                    if(start==pos)throw unsupportedToml();part=text.substring(start,pos);
                }
                if(part.length()>150||parts.size()>=10)throw unsupportedToml();
                parts.add(part);space(false);if(!peek('.'))return List.copyOf(parts);pos++;
            }
        }
        private Object value(int depth){
            tick();if(depth>8)throw unsupportedToml();space(false);if(end())throw unsupportedToml();
            if(peek('"')||peek('\''))return string();
            if(peek('[')){
                pos++;List<Object> values=new ArrayList<>();space(true);
                if(peek(']')){pos++;return values;}
                while(true){
                    if(values.size()>=500)throw unsupportedToml();
                    values.add(value(depth+1));space(true);
                    if(peek(']')){pos++;return values;}
                    expect(',');space(true);if(peek(']')){pos++;return values;}
                }
            }
            if(peek('{')){
                pos++;Map<String,Object> values=new LinkedHashMap<>();space(false);
                if(peek('}')){pos++;return values;}
                while(true){
                    if(values.size()>=500)throw unsupportedToml();
                    List<String> names=key();space(false);expect('=');
                    String name=String.join(".",names);Object v=value(depth+1);
                    if(values.putIfAbsent(name,v)!=null)throw unsupportedToml();space(false);
                    if(peek('}')){pos++;return values;}
                    expect(',');
                }
            }
            int start=pos;
            while(!end()&&",]}#\r\n".indexOf(text.charAt(pos))<0)pos++;
            if(text.substring(start,pos).strip().isEmpty())throw unsupportedToml();
            return UNSUPPORTED_LITERAL;
        }
        private Object string(){
            char quote=text.charAt(pos++);
            boolean multi=pos+1<text.length()&&text.charAt(pos)==quote&&text.charAt(pos+1)==quote;
            if(multi)pos+=2;
            int start=pos;boolean escaped=false;
            while(!end()){
                char c=text.charAt(pos++);
                if(c==quote){
                    if(!multi)return escaped?UNSUPPORTED_LITERAL:text.substring(start,pos-1);
                    if(pos+1<text.length()&&text.charAt(pos)==quote&&text.charAt(pos+1)==quote){
                        pos+=2;
                        // TOML allows one or two extra quote characters at end of multi strings.
                        int extra=0;while(!end()&&text.charAt(pos)==quote&&extra++<2)pos++;
                        return UNSUPPORTED_LITERAL;
                    }
                }else if(c=='\\'&&quote=='"'){
                    if(end())throw unsupportedToml();escaped=true;pos++;
                }else if(!multi&&(c=='\r'||c=='\n'))throw unsupportedToml();
                else if(c<0x20&&c!='\n'&&c!='\r'&&c!='\t')throw unsupportedToml();
            }
            throw unsupportedToml();
        }
        private void space(boolean newline){
            while(!end()){
                char c=text.charAt(pos);
                if(c==' '||c=='\t'||(newline&&(c=='\r'||c=='\n')))pos++;
                else if(c=='#'){while(!end()&&!peek('\r')&&!peek('\n'))pos++;}
                else return;
            }
        }
        private void tick(){if(++items>6000)throw unsupportedToml();}
        private boolean end(){return pos>=text.length();}
        private boolean peek(char c){return !end()&&text.charAt(pos)==c;}
        private void expect(char c){if(!peek(c))throw unsupportedToml();pos++;}
    }
}
