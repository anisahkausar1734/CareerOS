package com.careeros.careeros_backend.service;

import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** Recognition-only plain text inspection. No rendering, execution, links,
 * instructions, snippets, identifiers, literals or arbitrary text leave this class. */
final class PublicReadmeInspector {
    static final int MAX_BYTES=32*1024, MAX_LINES=1500, MAX_LINE=1024;
    static final List<String> ROOT_NAMES=List.of("readme.md","readme.markdown","readme.rst","readme.txt","readme");
    static final Set<String> SIGNALS=Set.of("INTRO_PROSE","PURPOSE","FEATURES","SETUP","USAGE","TESTING","DESIGN","RESULTS","LIMITATIONS","CONTRIBUTION","LICENSE","SETUP_COMMAND","RUN_COMMAND","TEST_COMMAND");
    static final Set<String> STATUSES=Set.of("CHECKED","PARTIAL","NO_ROOT_README","TOO_LARGE","EMPTY","UNREADABLE","UNAVAILABLE","NOT_ASSESSED");
    record Result(String status,List<String> signals,int sections){}
    static Result status(String status){return new Result(status,List.of(),0);}
    static String rootPath(Collection<String> paths){
        return paths.stream().filter(p->p!=null&&!p.contains("/")&&ROOT_NAMES.contains(p.toLowerCase(Locale.ROOT)))
                .min(Comparator.comparingInt((String p)->ROOT_NAMES.indexOf(p.toLowerCase(Locale.ROOT))).thenComparing(p->p)).orElse(null);
    }
    private static String category(String label){
        String s=label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 /-]"," ").trim().replaceAll("\\s+"," ");
        if(s.matches("(?:overview|introduction|about|about (?:the |this )?project|project overview|project description|purpose|problem statement|description|why this project|what is this project)"))return "PURPOSE";
        if(s.matches("(?:features|key features|main features|functionality|functionalities|how it works|capabilities)"))return "FEATURES";
        if(s.matches("(?:getting started|installation|install|setup|set up|prerequisites|requirements|local setup|quick start|quickstart|build instructions|how to install)"))return "SETUP";
        if(s.matches("(?:usage|how to use|how to run|run|running|running locally|local run|examples|example|demo|demonstration|sample usage)"))return "USAGE";
        if(s.matches("(?:tests|testing|test|running tests|how to test|test cases|test results|validation)"))return "TESTING";
        if(s.matches("(?:architecture|design|system design|project structure|technical design|tech stack|technology stack|implementation|data model)"))return "DESIGN";
        if(s.matches("(?:results|outcomes|evaluation|performance|metrics|results and evaluation)"))return "RESULTS";
        if(s.matches("(?:limitations|known limitations|known issues|future work|trade-offs|constraints|caveats|limitations and future work)"))return "LIMITATIONS";
        if(s.matches("(?:contributing|contribution|contributions|contributors|credits|acknowledgements|acknowledgments|attribution)"))return "CONTRIBUTION";
        if(s.matches("(?:license|licence|licensing)"))return "LICENSE";
        return null;
    }
    private static final Pattern WORD=Pattern.compile("[A-Za-z]{2,}");
    private static int words(String line){
        var m=WORD.matcher(line);int n=0;while(m.find()&&n<20)n++;return n;
    }
    private static String command(String line){
        String s=line.strip().toLowerCase(Locale.ROOT).replaceFirst("^\\$\\s+","").replaceFirst("^`+","").replaceFirst("`+$","");
        if(s.matches("(?:npm\\s+(?:test|run\\s+test)|pnpm\\s+test|yarn\\s+test|pytest|python(?:3)?\\s+(?:-m\\s+pytest|manage\\.py\\s+test)|\\.?/?mvnw?\\s+(?:test|verify)|\\.?/?gradlew?\\s+test)(?:\\s+.*)?"))return "TEST_COMMAND";
        if(s.matches("(?:npm\\s+(?:install|ci)|pnpm\\s+(?:install|i)|yarn\\s+install|pip(?:3)?\\s+install|python(?:3)?\\s+-m\\s+venv|docker\\s+(?:build|compose\\s+build)|git\\s+clone)(?:\\s+.*)?"))return "SETUP_COMMAND";
        if(s.matches("(?:npm\\s+(?:start|run\\s+(?:dev|start|serve))|pnpm\\s+(?:dev|start)|yarn\\s+(?:dev|start)|python(?:3)?\\s+manage\\.py\\s+runserver|docker\\s+compose\\s+up|\\.?/?mvnw?\\s+spring-boot:run)(?:\\s+.*)?"))return "RUN_COMMAND";
        return null;
    }
    static Result inspect(byte[] content){
        if(content==null)return status("UNAVAILABLE");
        if(content.length==0)return status("EMPTY");
        if(content.length>MAX_BYTES)return status("TOO_LARGE");
        final String data;
        try{
            data=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(content)).toString();
        }catch(Exception ex){return status("UNREADABLE");}
        if(data.codePoints().anyMatch(c->c<32&&c!='\n'&&c!='\r'&&c!='\t'))return status("UNREADABLE");
        if(data.isBlank())return status("EMPTY");
        String[] lines=data.split("\\r?\\n",-1);
        boolean partial=lines.length>MAX_LINES,comment=false,fenced=false,intro=true;
        String htmlBlock=null,topic=null;
        Set<String> signals=new LinkedHashSet<>();int introWords=0;Map<String,Integer> sectionWords=new HashMap<>();
        for(int i=0;i<Math.min(lines.length,MAX_LINES);i++){
            String line=lines[i];if(line.length()>MAX_LINE){partial=true;continue;}
            // Remove HTML comments rather than treating hidden prompts as documentation.
            StringBuilder visible=new StringBuilder();
            for(int p=0;p<line.length();){
                if(comment){int end=line.indexOf("-->",p);if(end<0)break;comment=false;p=end+3;}
                else{int start=line.indexOf("<!--",p);if(start<0){visible.append(line,p,line.length());break;}visible.append(line,p,start);comment=true;p=start+4;}
            }
            String trimmed=visible.toString().strip();if(trimmed.isEmpty())continue;
            String lower=trimmed.toLowerCase(Locale.ROOT);
            if(htmlBlock!=null){if(lower.contains("</"+htmlBlock+">"))htmlBlock=null;continue;}
            if(!fenced&&lower.matches("^<(?:script|style|iframe|svg|pre)(?:[ >].*)?")){
                String kind=lower.substring(1).split("[ >]",2)[0];if(!lower.contains("</"+kind+">"))htmlBlock=kind;continue;
            }
            if(trimmed.startsWith("```")||trimmed.startsWith("~~~")){fenced=!fenced;continue;}
            if(fenced||trimmed.startsWith("`")){
                String mark=command(trimmed);if(mark!=null){
                    signals.add(mark);
                    if(topic!=null&&(("SETUP".equals(topic)&&"SETUP_COMMAND".equals(mark))||("USAGE".equals(topic)&&"RUN_COMMAND".equals(mark))||("TESTING".equals(topic)&&"TEST_COMMAND".equals(mark))))signals.add(topic);
                }
                continue;
            }
            if(trimmed.startsWith("<")||trimmed.startsWith("![")||trimmed.startsWith("["))continue;
            int level=0;while(level<trimmed.length()&&trimmed.charAt(level)=='#')level++;
            if(level>=1&&level<=6&&level<trimmed.length()&&Character.isWhitespace(trimmed.charAt(level))){
                topic=category(trimmed.substring(level));if(level>1||topic!=null)intro=false;continue;
            }
            if(i+1<Math.min(lines.length,MAX_LINES)&&lines[i+1].strip().matches("(?:={3,}|-{3,})")){
                topic=category(trimmed);if(topic!=null||i>0)intro=false;i++;continue;
            }
            int n=words(trimmed);if(n==0)continue;
            if(topic!=null){int sum=sectionWords.merge(topic,n,Integer::sum);if(sum>=3)signals.add(topic);}
            else if(intro){introWords+=n;if(introWords>=8)signals.add("INTRO_PROSE");}
        }
        if(comment||fenced||htmlBlock!=null)partial=true;
        int sections=(int)signals.stream().filter(s->!s.endsWith("_COMMAND")).count();
        return new Result(partial?"PARTIAL":"CHECKED",List.copyOf(signals),sections);
    }
}
