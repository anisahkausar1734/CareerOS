package com.careeros.careeros_backend.service;

import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** Bounded, conservative lexical checks on selected public-source blobs. No execution,
 * AST/compiler loading, arbitrary path fetches, snippets, names or literal contents emitted. */
final class PublicSourceInspector {
    static final int MAX_BYTES=24*1024;
    enum Kind { TEST, WEB, DATA, UI, ML, SERVICE, ENTRY, GENERAL }
    record Candidate(String path,String language,Kind kind,boolean test){}
    private static final Pattern SAFE=Pattern.compile("[A-Za-z0-9_./-]{1,220}");
    private static final Set<String> ROOT_FILES=Set.of("app.py","main.py","model.py","train.py","predict.py","pipeline.py","manage.py","app.js","app.ts","server.js","server.ts","index.js","index.ts","App.jsx","App.tsx");
    private static final List<String> ROOTS=List.of("src/","app/","tests/","test/","models/","controllers/","services/","routes/","frontend/src/","frontend/app/","frontend/tests/","backend/src/","backend/app/","backend/tests/","backend/routes/","backend/models/","server/src/","server/app/","server/tests/","client/src/","client/app/","client/tests/");
    private static final Pattern EXCLUDED=Pattern.compile("(?i)(?:^|/)(?:node_modules|vendor|vendors|dist|build|target|generated|__pycache__|fixtures|mocks|assets|static|public|docs|examples|third_party|external|config|configs|configuration|secrets?|credentials?|certs?|keys?|private|settings|venv|virtualenv|env|site-packages|dist-packages|migrations|coverage|cache|backups?|tmp|temp|third-party|bower_components|polyfills)(?:/|$)");
    static Candidate candidate(String path){
        if(path==null||!SAFE.matcher(path).matches()||path.startsWith("/")||path.contains("//")||path.contains("..")||EXCLUDED.matcher(path).find())return null;
        String lc=path.toLowerCase(Locale.ROOT);
        for(String part:lc.split("/"))if(part.startsWith(".")||part.contains("secret")||part.contains("credential")||part.contains("password")||part.contains("apikey")||part.contains("api_key")||part.contains("access_token")||part.contains("private_key")||part.contains("config")||part.contains("settings")||part.contains("generated")||part.contains("privatekey")||part.contains("accesskey")||part.contains("auth_token")||part.contains("oauth_token"))return null;
        if(lc.endsWith(".min.js")||lc.endsWith(".d.ts")||lc.endsWith(".bundle.js")||lc.endsWith(".map")||lc.contains("testdata"))return null;
        String base=lc.substring(lc.lastIndexOf('/')+1);
        if(base.matches("(?:.*[_-])?polyfills?\\.(?:js|ts)"))return null;
        String language=lc.endsWith(".java")?"Java":lc.endsWith(".py")?"Python":lc.endsWith(".tsx")||lc.endsWith(".ts")?"TypeScript":lc.endsWith(".jsx")||lc.endsWith(".js")?"JavaScript":null;
        if(language==null||Set.of("__init__.py","setup.py","conftest.py","token.py","tokens.py","secrets.py","credentials.py").contains(base))return null;
        // Package-shaped Python modules (including Django apps) and ordinary
        // mono-repo source directories. Exclusions above still apply to every
        // segment; no generated, vendor, environment, settings or secret paths.
        String[] parts=path.split("/");
        boolean packagePath=parts.length<=12;
        for(int i=0;i<parts.length-1;i++)if(!parts[i].matches("[A-Za-z_][A-Za-z0-9_-]{0,79}"))packagePath=false;
        boolean javaPath=lc.matches("(?:[a-z0-9_-]+/){0,6}src/(?:main|test)/java/.+\\.java")||lc.matches("[a-z_$][a-z0-9_$]{0,79}\\.java");
        boolean pythonPath=packagePath&&base.matches("[a-z_][a-z0-9_]{0,79}\\.py");
        boolean jsPath=packagePath&&(!lc.contains("/")||lc.matches("(?:[a-z0-9_-]+/){0,6}(?:src|app|apps|pages|components|routes|controllers|services|models|test|tests|lib|js|javascript|scripts)/.+\\.(?:js|jsx|ts|tsx)"));
        boolean allowed=ROOT_FILES.contains(path)||ROOTS.stream().anyMatch(lc::startsWith)||javaPath||language.equals("Python")&&pythonPath||("JavaScript".equals(language)||"TypeScript".equals(language))&&jsPath;
        if(!allowed||language.equals("Java")&&!javaPath)return null;
        boolean test=lc.contains("/test/")||lc.startsWith("test/")||lc.startsWith("tests/")||lc.contains("/tests/")||base.matches(".*(?:test|tests)\\.java")||base.matches(".*(?:\\.test|\\.spec)\\.(?:js|jsx|ts|tsx)")||base.startsWith("test_")||base.endsWith("_test.py")||base.equals("tests.py")||base.equals("test.py");
        Kind kind=test?Kind.TEST:base.matches(".*(?:controller|router|route|view|endpoint).*")||base.equals("urls.py")||lc.contains("/routes/")||lc.contains("/controllers/")?Kind.WEB:
            (base.matches(".*(?:repository|dao|entity|database|schema|model).*")&&!language.equals("Python")||language.equals("Python")&&(base.matches("(?:models?|schemas?|database|repository|repositories|crud|db)\\.py")||lc.contains("/schemas/")||lc.contains("/models/")||lc.contains("/repositories/")))?Kind.DATA:
            language.equals("Python")&&base.matches(".*(?:train|model|predict|pipeline|evaluat|inference).*")?Kind.ML:
            lc.endsWith(".jsx")||lc.endsWith(".tsx")||lc.contains("/components/")||lc.contains("/pages/")?Kind.UI:
            base.contains("service")||lc.contains("/services/")?Kind.SERVICE:
            ROOT_FILES.contains(path)||base.contains("application")?Kind.ENTRY:Kind.GENERAL;
        return new Candidate(path,language,kind,test);
    }
    private static boolean matches(String code,String regex){return Pattern.compile(regex,Pattern.MULTILINE).matcher(code).find();}
    private static boolean any(String code,String...regex){for(String r:regex)if(matches(code,r))return true;return false;}
    static List<String> inspect(Candidate candidate,byte[] bytes)throws Exception{
        if(candidate==null||bytes==null||bytes.length==0||bytes.length>MAX_BYTES||!candidate.equals(candidate(candidate.path)))throw new IllegalArgumentException("Unsupported source sample");
        String source=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        if(source.indexOf('\0')>=0)throw new IllegalArgumentException("Binary source sample");
        if(candidate.language.equals("Java")&&Pattern.compile("\\\\u+[0-9a-fA-F]{4}").matcher(source).find())throw new IllegalArgumentException("Ambiguous Java Unicode lexical sample");
        String code=strip(source,candidate.language);
        if(candidate.language.equals("JavaScript")||candidate.language.equals("TypeScript")){
            // JSX text nodes are literal text, not executed expressions. Mask simple
            // text runs; ambiguous cases may lose signals rather than manufacture them.
            code=Pattern.compile(">[^<>{}]{0,24000}<").matcher(code).replaceAll("><");
        }
        LinkedHashSet<String> out=new LinkedHashSet<>();
        switch(candidate.language){
            case "Java" -> java(code,candidate.test,out);
            case "Python" -> python(code,candidate.path,candidate.test,out);
            default -> javascript(code,candidate.test,out);
        }
        return List.copyOf(out);
    }
    private static void java(String c,boolean test,Set<String> out){
        boolean method=matches(c,"\\b(?:public|private|protected|static|final|synchronized)\\s+(?:(?:public|private|protected|static|final|synchronized)\\s+)*[A-Za-z_$][\\w$<>?,.\\[\\] ]{0,100}\\s+[A-Za-z_$][\\w$]*\\s*\\([^;{}]{0,200}\\)\\s*(?:throws\\s+[\\w., ]{1,80}\\s*)?\\{")||matches(c,"^\\s*[A-Za-z_$][\\w$<>?,.\\[\\]]{0,80}\\s+[A-Za-z_$][\\w$]*\\s*\\([^;{}]{0,200}\\)\\s*(?:throws\\s+[\\w., ]{1,80}\\s*)?\\{");
        if(test){
            if(any(c,"@(?:Test|ParameterizedTest|RepeatedTest)\\b")&&any(c,"\\bassert(?:Equals|True|False|NotNull|Null|Throws|DoesNotThrow|That|All|Same|NotEquals)\\s*\\(","\\b(?:assertThat|assertThatThrownBy|expect)\\s*\\(","\\.andExpect\\s*\\("))out.add("JAVA_TEST_ASSERTION");
            if(matches(c,"\\b(?:MockMvc|WebTestClient)\\b")&&any(c,"\\.perform\\s*\\(","\\.exchange\\s*\\(")&&any(c,"\\.andExpect\\s*\\(","\\.expectStatus\\s*\\("))out.add("JAVA_WEB_TEST");
            if(any(c,"@DataJpaTest\\b","@SpringBootTest\\b")&&matches(c,"\\bassert(?:Equals|True|False|NotNull|That)\\s*\\("))out.add("JAVA_INTEGRATION_TEST");
            return;
        }
        if(method&&any(c,"\\b(?:if|for|while|switch)\\s*\\(","\\breturn\\s+(?!(?:null|false|true)\\s*;)[A-Za-z_$0-9(][^;{}]{0,140};","\\b[A-Za-z_$][\\w$]*\\s*\\.\\s*[A-Za-z_$][\\w$]*\\s*\\("))out.add("JAVA_IMPLEMENTATION");
        if(any(c,"@(?:RestController|Controller)\\b")&&any(c,"@(?:GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping|RequestMapping)\\b")&&method)out.add("JAVA_WEB_HANDLER");
        if(matches(c,"@Service\\b")&&method)out.add("JAVA_SERVICE");
        if((matches(c,"\\bimport\\s+org\\.springframework\\.data\\.repository\\.Repository\\s*;")&&matches(c,"\\bextends\\s+Repository\\b")||any(c,"\\b(?:extends|implements)\\s+(?:JpaRepository|CrudRepository|MongoRepository|PagingAndSortingRepository)\\b","@Entity\\b[\\s\\S]{0,1500}@Id\\b","@Repository\\b"))&&any(c,"\\b(?:interface|class)\\s+[A-Za-z_$][\\w$]*","\\b(?:save|findById|query|persist)\\s*\\("))out.add("JAVA_PERSISTENCE");
        if(method&&any(c,"@(?:Valid|Validated|NotNull|NotBlank|Size|Pattern|Min|Max)\\b","\\bif\\s*\\([^)]{1,160}\\)\\s*\\{?\\s*throw\\b","\\bObjects\\s*\\.\\s*requireNonNull\\s*\\("))out.add("JAVA_VALIDATION");
        if(method&&any(c,"\\bcatch\\s*\\([^)]{1,120}\\)\\s*\\{","@ExceptionHandler\\b"))out.add("JAVA_ERROR_HANDLING");
        if(any(c,"\\bpublic\\s+static\\s+void\\s+main\\s*\\(","\\bSpringApplication\\s*\\.\\s*run\\s*\\("))out.add("JAVA_ENTRY");
    }
    /** Bounded Python declaration scanner over already masked source. It is not an AST.
     * Recognizes balanced multiline headers and indentation suites without retaining snippets.
     * A declaration's decorators and executable-looking body are considered together. */
    private record PyDeclaration(String name,String header,String body,String decorators,boolean function){}
    private static final Pattern PY_DECLARATION=Pattern.compile("^[ \\t]*(?:(?:async[ \\t]+)?def[ \\t]+([A-Za-z_][\\w]*)|class[ \\t]+([A-Za-z_][\\w]*))\\b");
    private static int indentation(String line){
        int columns=0;for(int i=0;i<line.length();i++){char x=line.charAt(i);if(x==' ')columns++;else if(x=='\t')columns+=8-columns%8;else break;}return columns;
    }
    private static List<PyDeclaration> pythonDeclarations(String code){
        String[] lines=code.split("\\R",-1);
        List<PyDeclaration> out=new ArrayList<>();
        for(int i=0;i<lines.length;i++){
            var declaration=PY_DECLARATION.matcher(lines[i]);if(!declaration.find())continue;
            boolean function=declaration.group(1)!=null;
            String name=function?declaration.group(1):declaration.group(2);
            StringBuilder header=new StringBuilder();
            int depth=0,end=-1,colon=-1;
            boolean opening=false,invalid=false;
            for(int j=i;j<lines.length&&j<i+32&&!invalid&&header.length()<2400;j++){
                String line=lines[j];int from=j==i?declaration.end():0;
                if(j>i)header.append('\n');
                for(int k=from;k<line.length();k++){
                    char x=line.charAt(k);
                    if(x=='('||x=='['||x=='{'){depth++;opening=true;}
                    else if(x==')'||x==']'||x=='}'){if(--depth<0){invalid=true;break;}}
                    if(x==':'&&depth==0){end=j;colon=k;break;}
                    header.append(x);
                    if(header.length()>2400){invalid=true;break;}
                }
                if(end>=0)break;
                if(depth==0)break; // Only continue clearly balanced multiline declarations.
            }
            if(invalid||end<0||function&&!opening)continue;
            int indent=indentation(lines[i]);
            StringBuilder body=new StringBuilder(lines[end].substring(colon+1)).append('\n');
            for(int j=end+1;j<lines.length;j++){
                if(!lines[j].isBlank()&&indentation(lines[j])<=indent)break;
                body.append(lines[j]).append('\n');
            }
            StringBuilder decorators=new StringBuilder();
            for(int j=i-1;j>=0&&j>=i-32;j--){
                String stripped=lines[j].strip();
                if(stripped.isEmpty())continue;
                int previous=indentation(lines[j]);
                if(previous<indent)break;
                if(previous==indent&&stripped.startsWith("@"))decorators.insert(0,stripped+"\n");
                else if(previous==indent&&!stripped.startsWith(")")&&!stripped.startsWith("]")&&!stripped.startsWith("}"))break;
            }
            out.add(new PyDeclaration(name,header.toString(),body.toString(),decorators.toString(),function));
        }
        return out;
    }
    private static String directPythonSuite(String body){
        String[] lines=body.split("\\R",-1);int minimum=Integer.MAX_VALUE;
        for(String line:lines)if(!line.isBlank())minimum=Math.min(minimum,indentation(line));
        StringBuilder direct=new StringBuilder();
        for(String line:lines)if(!line.isBlank()&&indentation(line)==minimum)direct.append(line.stripLeading()).append('\n');
        return direct.toString();
    }
    private static boolean meaningfulPythonBody(String body){
        return any(body,
            "^[ \\t]*(?:return|yield)[ \\t]+(?!(?:None|True|False|NotImplemented|\\.\\.\\.|\\[\\s*\\]|\\{\\s*\\}|\\(\\s*\\))[ \\t]*$)\\S",
            "^[ \\t]*[A-Za-z_][\\w]*(?:\\s*\\.[A-Za-z_][\\w]*)?[ \\t]*(?::[^=\\n]{1,120})?=(?!=)[ \\t]*\\S",
            "^[ \\t]*(?:await[ \\t]+)?(?!print\\b|logger\\b|logging\\b|pass\\b)[A-Za-z_][\\w]*(?:\\s*\\.[A-Za-z_][\\w]*)+[ \\t]*\\(",
            "^[ \\t]*raise[ \\t]+(?:[A-Za-z_][\\w]*\\.)?(?:ValueError|TypeError|HTTPException|ValidationError|RuntimeError)[ \\t]*\\(");
    }
    private static boolean meaningfulPythonAssertion(String body){
        var asserts=Pattern.compile("(?m)^[ \\t]*assert[ \\t]+([^\\n]+)").matcher(body);
        while(asserts.find()){
            String expression=asserts.group(1).strip();
            // Obvious constant-only, pass/ellipsis-like checks do not establish evidence.
            if(!expression.isEmpty()&&!expression.matches("[\\d\\s.,+*/%<>=!()\\-]+")
                &&!expression.matches("(?:True|False|None)(?:[ \\t]*[,;].*)?"))return true;
        }
        return any(body,"^[ \\t]*self\\s*\\.\\s*assert[A-Z][\\w]*\\s*\\(",
            "^[ \\t]*(?:async[ \\t]+)?with[ \\t]+pytest\\s*\\.\\s*raises\\s*\\([^\\n]*\\)[ \\t]*:[ \\t]*\\n[ \\t]+(?:await[ \\t]+)?[A-Za-z_][\\w.]*[ \\t]*\\(");
    }
    private static boolean pythonImport(String c,String module){
        return any(c,"^[ \\t]*from[ \\t]+"+module+"(?:\\.[A-Za-z_][\\w]*)*[ \\t]+import\\b",
            "^[ \\t]*import[ \\t]+"+module+"(?:\\.[A-Za-z_][\\w]*)*(?:[ \\t,]|$)");
    }
    private static Set<String> webReceivers(String c){
        Set<String> names=new HashSet<>();
        var assignments=Pattern.compile("(?m)^[ \\t]*([A-Za-z_][\\w]*)[ \\t]*(?::[^=\\n]{1,100})?=[ \\t]*(?:(?:fastapi|flask)\\.)?(?:FastAPI|APIRouter|Flask|Blueprint)[ \\t]*\\(").matcher(c);
        while(assignments.find())names.add(assignments.group(1));
        return names;
    }
    private static boolean webDecorator(PyDeclaration d,Set<String> receivers){
        var route=Pattern.compile("(?m)^@([A-Za-z_][\\w]*)[ \\t]*\\.[ \\t]*(?:route|api_route|get|post|put|delete|patch|options|head|websocket)[ \\t]*\\(").matcher(d.decorators);
        while(route.find())if(receivers.contains(route.group(1)))return true;
        return false;
    }
    private static void python(String c,String path,boolean test,Set<String> out){
        List<PyDeclaration> declarations=pythonDeclarations(c);
        List<PyDeclaration> functions=declarations.stream().filter(PyDeclaration::function).toList();
        List<PyDeclaration> classes=declarations.stream().filter(d->!d.function).toList();
        boolean fn=!functions.isEmpty();
        String bodies=String.join("\n",functions.stream().map(PyDeclaration::body).toList());
        boolean substantive=functions.stream().anyMatch(d->meaningfulPythonBody(d.body));
        boolean django=pythonImport(c,"django"),fastapi=pythonImport(c,"fastapi"),flask=pythonImport(c,"flask");
        boolean pydantic=pythonImport(c,"pydantic"),sqlalchemy=pythonImport(c,"sqlalchemy")||pythonImport(c,"sqlmodel");
        String base=path.substring(path.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);
        // Generated launchers are entry-point evidence only.
        if(!test&&django&&Set.of("manage.py","wsgi.py","asgi.py").contains(base)&&
            any(c,"\\bexecute_from_command_line\\s*\\(","\\bget_wsgi_application\\s*\\(","\\bget_asgi_application\\s*\\(")){
            out.add("PY_ENTRY");return;
        }
        boolean tested=functions.stream().anyMatch(d->d.name.startsWith("test")&&meaningfulPythonAssertion(d.body));
        boolean djangoTest=django&&matches(c,"^[ \\t]*from[ \\t]+django\\.test[ \\t]+import\\b")&&classes.stream().anyMatch(d->matches(d.header,"\\b(?:TestCase|SimpleTestCase|TransactionTestCase|LiveServerTestCase)\\b"))&&tested;
        if(test){
            if(tested)out.add("PY_TEST_ASSERTION");
            if(djangoTest)out.add("PY_DJANGO_TEST");
            if(tested&&(fastapi||pythonImport(c,"httpx"))&&(any(c,"\\b(?:TestClient|AsyncClient)\\s*\\(")||functions.stream().anyMatch(d->d.name.startsWith("test")&&matches(d.header,"\\b(?:TestClient|AsyncClient)\\b")))&&
                functions.stream().anyMatch(d->d.name.startsWith("test")&&meaningfulPythonAssertion(d.body)&&
                    any(d.body,"\\.(?:get|post|put|delete|patch)\\s*\\(","\\bstatus_code\\b")))out.add("PY_FASTAPI_TEST");
            return;
        }
        if(substantive)out.add("PY_IMPLEMENTATION");
        Set<String> receivers=webReceivers(c);
        boolean routed=(fastapi||flask)&&functions.stream().anyMatch(d->meaningfulPythonBody(d.body)&&webDecorator(d,receivers));
        if(routed){out.add("PY_WEB_HANDLER");if(fastapi)out.add("PY_FASTAPI_ROUTE");}
        if(fastapi&&functions.stream().anyMatch(d->meaningfulPythonBody(d.body)&&
            any(d.header,"\\b(?:Depends|Security)\\s*\\(")))out.add("PY_FASTAPI_DEPENDENCY");
        if(substantive&&(path.toLowerCase(Locale.ROOT).contains("/services/")||base.matches(".*service.*\\.py")))out.add("PY_SERVICE");

        boolean schema=pydantic&&classes.stream().anyMatch(d->matches(d.header,"\\b(?:BaseModel|RootModel)\\b")&&
            matches(directPythonSuite(d.body),"^[A-Za-z_][\\w]*[ \\t]*:[ \\t]*[A-Za-z_][\\w.\\[\\], |]{0,160}(?:[ \\t]*=|[ \\t]*$)"));
        if(schema){out.add("PY_PYDANTIC_SCHEMA");out.add("PY_VALIDATION");}
        boolean model=sqlalchemy&&classes.stream().anyMatch(d->matches(d.header,"\\b(?:Base|DeclarativeBase|SQLModel)\\b")&&
            matches(directPythonSuite(d.body),"^[A-Za-z_][\\w]*[ \\t]*(?::[^=\\n]{1,160})?=[ \\t]*(?:(?:sqlalchemy|orm)\\.)?(?:Column|mapped_column|relationship|Field)[ \\t]*\\("));
        if(model){out.add("PY_SQLALCHEMY_MODEL");out.add("PY_PERSISTENCE");}
        if(substantive&&any(bodies,"\\b(?:train_test_split|cross_val_score|classification_report|confusion_matrix|accuracy_score|precision_score|recall_score|f1_score|mean_squared_error)\\s*\\(","\\.fit\\s*\\(")&&any(c,"\\b(?:import\\s+(?:sklearn|torch|tensorflow)|from\\s+(?:sklearn|torch|tensorflow))\\b","\\.predict\\s*\\(","\\.fit\\s*\\("))out.add("PY_ML_WORKFLOW");
        if(substantive&&any(bodies,"\\b(?:train_test_split|cross_val_score|classification_report|confusion_matrix|accuracy_score|precision_score|recall_score|f1_score|mean_squared_error)\\s*\\("))out.add("PY_EVALUATION");
        if(substantive&&any(bodies,"\\b(?:read_csv|DataFrame)\\s*\\(","\\.(?:dropna|fillna|groupby|merge|transform|drop_duplicates)\\s*\\("))out.add("PY_DATA_TRANSFORM");
        if(substantive&&any(bodies,"\\.(?:execute|commit|rollback|query)\\s*\\(","\\b(?:create_engine|sqlite3\\.connect)\\s*\\("))out.add("PY_PERSISTENCE");
        if(substantive&&sqlalchemy&&any(bodies,"\\.(?:add|add_all|flush|refresh|scalars|scalar_one_or_none|scalar_one|delete)\\s*\\(","\\b(?:select|insert|update|delete)\\s*\\("))out.add("PY_PERSISTENCE");
        if(substantive&&any(bodies,"^[ \\t]*except(?:[ \\t]+[^:\\n]{1,100})?:[ \\t]*\\n[ \\t]+(?:raise|return|await|[A-Za-z_][\\w.]*[ \\t]*\\()","^[ \\t]*raise[ \\t]+(?:[A-Za-z_][\\w]*\\.)?(?:ValueError|TypeError|HTTPException|ValidationError|RuntimeError)\\s*\\("))out.add("PY_ERROR_HANDLING");
        if(substantive&&any(bodies,"^[ \\t]*if[ \\t]+[^:\\n]{1,160}:[ \\t]*\\n[ \\t]+raise\\b","\\b(?:field_validator|model_validator)\\s*\\("))out.add("PY_VALIDATION");
        if(fastapi&&functions.stream().anyMatch(d->meaningfulPythonBody(d.body)&&
            any(d.header,"\\b(?:Query|Path|Body|Header|Cookie)\\s*\\([^)]{0,250}\\b(?:min_length|max_length|ge|gt|le|lt|pattern)\\s*=")))out.add("PY_VALIDATION");
        if(django){
            boolean models=matches(c,"^\\s*from\\s+django\\.db\\s+import[^\\n]{0,120}\\bmodels\\b")&&matches(c,"^\\s*class\\s+[A-Za-z_][\\w]*\\s*\\(\\s*models\\s*\\.\\s*Model\\s*\\)\\s*:")&&matches(c,"^\\s+[A-Za-z_][\\w]*\\s*=\\s*models\\s*\\.\\s*(?:[A-Z][A-Za-z]*Field|ForeignKey|OneToOneField|ManyToManyField)\\s*\\(");
            if(models)out.add("PY_DJANGO_MODEL");
            boolean djangoViewImport=any(c,"^\\s*from\\s+django\\.(?:shortcuts|http|views)(?:\\.[A-Za-z_][\\w]*)*\\s+import\\b","^\\s*import\\s+django\\.views\\b");
            boolean view=djangoViewImport&&(fn&&any(c,"\\breturn\\s+(?:render|redirect|HttpResponse|JsonResponse|HttpResponseRedirect)\\s*\\(","\\bget_object_or_404\\s*\\(")||matches(c,"^\\s*class\\s+[A-Za-z_][\\w]*\\s*\\([^)]{0,120}\\b(?:ListView|DetailView|CreateView|UpdateView|DeleteView|TemplateView|FormView)\\b[^)]{0,80}\\)\\s*:")&&any(c,"^\\s+(?:model|template_name|form_class|context_object_name|queryset)\\s*=\\s*\\S","^\\s*def\\s+(?:get_queryset|get_context_data|form_valid)\\s*\\("));
            if(view){out.add("PY_DJANGO_VIEW");out.add("PY_WEB_HANDLER");}
            if(matches(c,"^\\s*from\\s+django\\.urls\\s+import[^\\n]{0,120}\\b(?:path|re_path)\\b")&&matches(c,"^\\s*urlpatterns\\s*=\\s*\\[")&&matches(c,"\\b(?:path|re_path)\\s*\\("))out.add("PY_DJANGO_URLS");
            boolean form=matches(c,"^\\s*from\\s+django\\s+import[^\\n]{0,120}\\bforms\\b")&&matches(c,"^\\s*class\\s+[A-Za-z_][\\w]*\\s*\\(\\s*forms\\s*\\.\\s*(?:Form|ModelForm)\\s*\\)\\s*:")&&any(c,"^\\s+[A-Za-z_][\\w]*\\s*=\\s*forms\\s*\\.\\s*[A-Z][A-Za-z]*Field\\s*\\(","^\\s+class\\s+Meta\\s*:","^\\s*def\\s+clean(?:_[A-Za-z_][\\w]*)?\\s*\\(");
            if(form)out.add("PY_DJANGO_FORM");
            if(form&&matches(c,"^\\s*def\\s+clean(?:_[A-Za-z_][\\w]*)?\\s*\\(")&&matches(c,"\\braise\\s+(?:forms\\s*\\.\\s*)?ValidationError\\s*\\(")){out.add("PY_DJANGO_VALIDATION");out.add("PY_VALIDATION");}
            if(fn&&matches(c,"\\b[A-Za-z_][\\w]*\\s*\\.\\s*objects\\s*\\.\\s*(?:filter|get|all|create|update|exclude|order_by|annotate)\\s*\\("))out.add("PY_PERSISTENCE");
        }
        if(fn&&matches(c,"^[ \\t]*if[ \\t]+__name__[ \\t]*==[ \\t]*:"))out.add("PY_ENTRY"); // Masked main-guard shape only.
    }
    /** Classic function declarations and expressions (including prototype methods
     * and callbacks) need evidence INSIDE their own balanced body. A function name,
     * unrelated top-level call, or comment/string does not establish implementation. */
    private static final Pattern CLASSIC_FUNCTION=Pattern.compile("\\b(?:async\\s+)?function(?:\\s+[A-Za-z_$][\\w$]*)?\\s*\\([^(){}]{0,200}\\)\\s*\\{");
    private static boolean classicFunctionImplementation(String code){
        var functions=CLASSIC_FUNCTION.matcher(code);int checked=0;
        while(functions.find()&&checked++<128){
            int from=functions.end(),depth=1,end=from;
            for(;end<code.length();end++){
                char x=code.charAt(end);
                if(x=='{')depth++;
                else if(x=='}'&&--depth==0)break;
            }
            if(depth!=0)continue;
            String body=code.substring(from,end);
            if(any(body,
                "\\breturn\\s+(?!(?:null|undefined|true|false)\\b)[^;{}\\s]",
                "\\breturn\\s*\\{\\s*[A-Za-z_$][\\w$]*\\s*:",
                "\\b(?:this|[A-Za-z_$][\\w$]*)\\s*\\.\\s*[A-Za-z_$][\\w$]*(?:\\s*\\[[^\\]{};]{1,100}\\])?\\s*(?:=(?!=|>)|[+*/%-]=)\\s*[^;{}\\s]",
                "\\b(?!console\\b)[A-Za-z_$][\\w$]*(?:\\s*\\.\\s*[A-Za-z_$][\\w$]*)*\\s*\\.\\s*[A-Za-z_$][\\w$]*\\s*\\(",
                "\\b(?:fetch|useState|useEffect|useReducer|createRoot)\\s*\\(",
                "\\bnew\\s+(?!Error\\b|TypeError\\b|RangeError\\b)[A-Za-z_$][\\w$]*\\s*\\(",
                "\\b(?:var|let|const)\\s+[A-Za-z_$][\\w$]*\\s*=\\s*[A-Za-z_$][\\w$]*\\s*\\("))return true;
        }
        return false;
    }
    private static void javascript(String c,boolean test,Set<String> out){
        boolean classic=classicFunctionImplementation(c);
        boolean modern=any(c,"\\b(?:const|let)\\s+[A-Za-z_$][\\w$]*\\s*=\\s*(?:async\\s*)?(?:\\([^)]{0,200}\\)|[A-Za-z_$][\\w$]*)\\s*=>","\\b(?:export\\s+(?:default\\s+)?)?class\\s+[A-Za-z_$][\\w$]*\\b");
        boolean fn=classic||modern;
        if(test){
            if(any(c,"\\b(?:test|it)\\s*\\(","\\bdescribe\\s*\\(")&&any(c,"\\bexpect\\s*\\([^;]{0,160}\\)\\s*\\.(?:to[A-Z][\\w]*|not\\s*\\.\\s*to[A-Z][\\w]*)\\s*\\(","\\bassert\\s*\\.\\s*(?:equal|strictEqual|deepEqual|deepStrictEqual|ok|throws|rejects)\\s*\\("))out.add("JS_TEST_ASSERTION");
            return;
        }
        if(classic||modern&&any(c,"\\breturn\\s+[^;{}\\s]","\\b(?:if|for|while|switch)\\s*\\(","=>\\s*[^;{}\\s]","\\b(?:fetch|useState|useEffect|useReducer|createRoot)\\s*\\(","\\.[A-Za-z_$][\\w$]*\\s*\\("))out.add("JS_IMPLEMENTATION");
        if(fn&&any(c,"\\buse(?:State|Effect|Reducer|Memo|Callback)\\s*\\(","\\bReact\\s*\\.\\s*use(?:State|Effect|Reducer)\\s*\\("))out.add("JS_UI_STATE");
        if(fn&&any(c,"\\b(?:app|router|server)\\s*\\.\\s*(?:get|post|put|delete|patch)\\s*\\("))out.add("JS_WEB_HANDLER");
        if(fn&&any(c,"\\b(?:fetch|axios\\s*\\.\\s*(?:get|post|put|patch|delete))\\s*\\("))out.add("JS_API_CALL");
        if(fn&&any(c,"\\.(?:findOne|findById|insertOne|updateOne|deleteOne|query|transaction)\\s*\\(","\\bprisma\\s*\\."))out.add("JS_PERSISTENCE");
        if(fn&&any(c,"\\bcatch\\s*(?:\\([^)]{0,120}\\))?\\s*\\{","\\.catch\\s*\\("))out.add("JS_ERROR_HANDLING");
        if(fn&&any(c,"\\b(?:z\\s*\\.\\s*object|Joi\\s*\\.\\s*object)\\s*\\(","\\bif\\s*\\([^)]{1,160}\\)\\s*\\{?\\s*throw\\b","\\.safeParse\\s*\\("))out.add("JS_VALIDATION");
        if(fn&&any(c,"\\b(?:createRoot|ReactDOM\\s*\\.\\s*render)\\s*\\(","\\b(?:app|server)\\s*\\.\\s*listen\\s*\\("))out.add("JS_ENTRY");
    }
    /** Strip comments, quoted literals and template bodies before lexical pattern checks.
     * Unsupported/unterminated lexical constructs fail conservatively. Newlines preserved. */
    static String strip(String source,String language){
        boolean python=language.equals("Python"),js=language.equals("JavaScript")||language.equals("TypeScript");
        StringBuilder out=new StringBuilder(source.length());
        for(int i=0;i<source.length();){
            char c=source.charAt(i),next=i+1<source.length()?source.charAt(i+1):0;
            if(python&&c=='#'||!python&&c=='/'&&next=='/'){
                while(i<source.length()&&source.charAt(i)!='\n'){out.append(' ');i++;}continue;
            }
            if(!python&&c=='/'&&next=='*'){
                out.append("  ");i+=2;boolean closed=false;
                while(i<source.length()){
                    char a=source.charAt(i);
                    if(a=='*'&&i+1<source.length()&&source.charAt(i+1)=='/'){out.append("  ");i+=2;closed=true;break;}
                    out.append(a=='\n'?'\n':' ');i++;
                }
                if(!closed)throw new IllegalArgumentException("Incomplete lexical sample");continue;
            }
            if(js&&c=='`'){
                int end=templateEnd(source,i,0);
                while(i<end){out.append(source.charAt(i)=='\n'?'\n':' ');i++;}
                continue;
            }
            if(c=='\''||c=='"'){
                boolean triple=(python||language.equals("Java"))&&i+2<source.length()&&source.charAt(i+1)==c&&source.charAt(i+2)==c;
                int width=triple?3:1;out.append(" ".repeat(width));i+=width;boolean closed=false;
                while(i<source.length()){
                    char a=source.charAt(i);
                    if(a=='\\'&&i+1<source.length()){out.append(' ');i++;out.append(source.charAt(i)=='\n'?'\n':' ');i++;continue;}
                    if(a==c&&(!triple||i+2<source.length()&&source.charAt(i+1)==c&&source.charAt(i+2)==c)){out.append(" ".repeat(width));i+=width;closed=true;break;}
                    if(a=='\n'&&!triple&&c!='`')throw new IllegalArgumentException("Incomplete lexical sample");
                    out.append(a=='\n'?'\n':' ');i++;
                }
                if(!closed)throw new IllegalArgumentException("Incomplete lexical sample");continue;
            }
            if(js&&c=='/'&&regexStarts(out)){
                // Heuristic regex literal context. Never interpret contents as source.
                out.append(' ');i++;boolean cls=false,closed=false;
                while(i<source.length()){
                    char a=source.charAt(i);
                    if(a=='\n')break;
                    if(a=='\\'&&i+1<source.length()){out.append("  ");i+=2;continue;}
                    if(a=='[')cls=true;else if(a==']')cls=false;
                    if(a=='/'&&!cls){out.append(' ');i++;while(i<source.length()&&Character.isLetter(source.charAt(i))){out.append(' ');i++;}closed=true;break;}
                    out.append(' ');i++;
                }
                if(!closed)throw new IllegalArgumentException("Ambiguous regex sample");continue;
            }
            out.append(c);i++;
        }
        return out.toString();
    }
    private static int templateEnd(String source,int start,int depth){
        if(depth>16)throw new IllegalArgumentException("Deep template sample");
        int i=start+1;
        while(i<source.length()){
            char c=source.charAt(i);
            if(c=='\\'){i+=2;continue;}
            if(c=='`')return i+1;
            if(c=='$'&&i+1<source.length()&&source.charAt(i+1)=='{'){i=interpolationEnd(source,i+2,depth+1);continue;}
            i++;
        }
        throw new IllegalArgumentException("Unterminated template sample");
    }
    private static int interpolationEnd(String source,int i,int depth){
        if(depth>16)throw new IllegalArgumentException("Deep template expression");
        int braces=1;
        while(i<source.length()){
            char c=source.charAt(i),next=i+1<source.length()?source.charAt(i+1):0;
            if(c=='`'){i=templateEnd(source,i,depth+1);continue;}
            if(c=='\''||c=='"'){
                char quote=c;i++;boolean closed=false;
                while(i<source.length()){char a=source.charAt(i++);if(a=='\\'){i++;continue;}if(a==quote){closed=true;break;}}
                if(!closed)throw new IllegalArgumentException("Unterminated template string");continue;
            }
            if(c=='/'&&next=='/'){while(i<source.length()&&source.charAt(i)!='\n')i++;continue;}
            if(c=='/'&&next=='*'){int end=source.indexOf("*/",i+2);if(end<0)throw new IllegalArgumentException("Unterminated template comment");i=end+2;continue;}
            if(c=='{')braces++;else if(c=='}'&&--braces==0)return i+1;
            i++;
        }
        throw new IllegalArgumentException("Unterminated template expression");
    }
    private static boolean regexStarts(StringBuilder out){
        int i=out.length()-1;while(i>=0&&Character.isWhitespace(out.charAt(i)))i--;
        if(i<0)return true;
        if("=([{,:;!?&|".indexOf(out.charAt(i))>=0)return true;
        if(out.charAt(i)=='>'&&i>0&&out.charAt(i-1)=='=')return true;
        int start=Math.max(0,i-5);return out.substring(start,i+1).equals("return");
    }
}
