package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.service.LocalResumeReviewService.DocumentEvidence;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Positive wording cues from a bounded Projects block in the extracted text.
 * PDF reading order and any explicit entry labels still require confirmation.
 * No raw titles, snippets, identifiers, scores, link fetching, proof of
 * contribution, saved projects, profile, or provider input.
 */
final class ResumeProjectSectionEvidence {
    private ResumeProjectSectionEvidence(){}
    static final String VERSION="project-section-cues-v1";
    static final int MAX_LINES=120,MAX_BLOCK_CHARS=12000,MAX_ENTRIES=8;
    private static final Pattern EXPLICIT_ENTRY=Pattern.compile("(?i)^(?:project(?:\\h+(?:name|title|[1-9][0-9]?))?)\\h*:\\h*[^\\r\\n]{1,160}$");
    private static final Pattern TEST=Pattern.compile("(?i)\\b(?:test(?:ed|ing|s)?|unit tests?|integration tests?|regression tests?|validation|validated|evaluation|evaluated|benchmark(?:ed|ing|s)?|measured|debugged|simulation|simulated|experiment(?:ed|s)?|verified|verification)\\b");
    record Summary(int lineCount,List<String> terms,List<String> actionTerms,int actionLines,int testingLines,int numericResultLines){}
    record Result(String version,String status,String textCoverage,String boundary,String entryMode,Summary summary,List<Summary> entries){}
    private static Result result(String status,String coverage,String boundary){
        return new Result(VERSION,status,coverage,boundary,"UNCONFIRMED",null,List.of());
    }
    private static String coverage(DocumentEvidence evidence){
        if(evidence==null||!Boolean.TRUE.equals(evidence.hasPdf()))return "UNAVAILABLE";
        Integer pages=evidence.pageCount(),readable=evidence.pagesWithUsableText();
        return pages==null||readable==null?"UNKNOWN":pages.equals(readable)?"COMPLETE":readable>0?"PARTIAL":"UNAVAILABLE";
    }
    static Result inspect(String source,DocumentEvidence evidence){
        String coverage=coverage(evidence);
        if("UNAVAILABLE".equals(coverage)||source==null||source.length()>ResumeService.MAX_EXTRACTED_CHARS||!ResumeService.usableText(source))
            return result("UNAVAILABLE","UNAVAILABLE","UNKNOWN");
        List<String> lines=source.lines().map(String::strip).filter(line->!line.isEmpty()).toList();
        int heading=-1;
        for(int i=0;i<lines.size();i++){
            if(!ResumeDocumentEvidence.projectHeading(lines.get(i)))continue;
            if(heading>=0)return result("AMBIGUOUS",coverage,"UNKNOWN"); // competing regions; don't misattribute
            heading=i;
        }
        if(heading<0)return result("COMPLETE".equals(coverage)?"NOT_DETECTED":"AMBIGUOUS",coverage,"UNKNOWN");
        int chars=0,end=heading+1;
        List<String> block=new ArrayList<>();
        for(;end<lines.size();end++){
            String line=lines.get(end);
            if(ResumeDocumentEvidence.sectionBoundary(line))break;
            chars+=line.length()+1;
            if(chars>MAX_BLOCK_CHARS||block.size()==MAX_LINES)
                return result("LIMITED",coverage,"UNKNOWN"); // no truncated attribution
            block.add(line);
        }
        String boundary=end<lines.size()?"NEXT_RECOGNIZED_HEADING":"END_OF_TEXT";
        if(block.isEmpty())return result("EMPTY",coverage,boundary);
        Summary summary=summarize(block);
        if(summary.lineCount()==0)return result("EMPTY",coverage,boundary);
        // Explicit Project:/Project name:/Project N: labels only. Don't guess
        // arbitrary headings, dates, ordinary title lines or bullet boundaries.
        List<Summary> entries=new ArrayList<>();
        boolean explicit="COMPLETE".equals(coverage)&&EXPLICIT_ENTRY.matcher(block.get(0)).matches();
        if(explicit){
            List<String> detail=new ArrayList<>();
            for(int i=1;i<block.size();i++){
                String line=block.get(i);
                if(EXPLICIT_ENTRY.matcher(line).matches()){
                    if(detail.isEmpty()||entries.size()>=MAX_ENTRIES-1){explicit=false;break;}
                    entries.add(summarize(detail));detail.clear();
                }else detail.add(line);
            }
            if(explicit&&!detail.isEmpty())entries.add(summarize(detail));
            else explicit=false;
        }
        if(!explicit||entries.isEmpty()||entries.size()>MAX_ENTRIES)entries.clear();
        return new Result(VERSION,"REVIEWABLE",coverage,boundary,entries.isEmpty()?"UNCONFIRMED":"EXPLICIT_LABELS",summary,List.copyOf(entries));
    }
    private static Summary summarize(List<String> lines){
        List<String> content=new ArrayList<>(),actions=new ArrayList<>();
        int actionCount=0,testCount=0,resultCount=0;
        for(String line:lines){
            // A title label alone cannot show technologies used or contribution.
            if(EXPLICIT_ENTRY.matcher(line).matches())continue;
            line=LiteralResumeEvidence.maskContactTokens(line);
            content.add(line);
            if(ResumeDocumentEvidence.actionWording(line)){
                actionCount++;actions.add(line);
                if(ResumeDocumentEvidence.numericResultWording(line))resultCount++;
            }
            if(TEST.matcher(line).find())testCount++;
        }
        // Separator prevents creating a phrase from the end of one line and
        // the start of another. Contact tokens are masked by the literal catalog.
        return new Summary(content.size(),LiteralResumeEvidence.observedLabels(String.join(" | ",content)),LiteralResumeEvidence.observedLabels(String.join(" | ",actions)),actionCount,testCount,resultCount);
    }
}
