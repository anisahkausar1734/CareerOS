package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.service.LocalResumeReviewService.DocumentEvidence;
import com.careeros.careeros_backend.service.LocalResumeReviewService.EvidenceCheck;
import java.util.*;
import java.util.regex.Pattern;

/** Recognition-only, bounded private text review. No snippets, contact values, external calls,
 * OCR, document rendering, stored scores, or identity/functionality verification. */
final class ResumeDocumentEvidence {
    private static final Pattern EMAIL=Pattern.compile("(?i)(?<![a-z0-9._%+\\-])[a-z0-9._%+\\-]{1,64}@[a-z0-9.-]{1,190}\\.[a-z]{2,24}(?![a-z])");
    private static final Pattern PHONE=Pattern.compile("(?<![\\p{L}\\p{N}])(?:\\+?[0-9][0-9 ()-]{8,25}[0-9])(?![\\p{L}\\p{N}])");
    private static final Pattern LINK=Pattern.compile("(?i)(?:https?://[a-z0-9][a-z0-9.-]{1,200}\\.[a-z]{2,24}(?:/[^\\s<>]{1,200})?|\\b(?:github\\.com|linkedin\\.com)/[^\\s<>]{1,200})");
    private static final Pattern GRAD=Pattern.compile("(?i)\\b(?:graduat(?:ion|ing|e|ed)|expected\\h+(?:completion|degree)|anticipated\\h+(?:completion|degree))\\b[^\\r\\n]{0,45}\\b(?:19|20)[0-9]{2}\\b|\\b(?:19|20)[0-9]{2}\\b[^\\r\\n]{0,25}\\b(?:graduation|expected\\h+graduation)\\b");
    private static final Pattern EDUCATION_EXPECTED=Pattern.compile("(?i)\\b(?:expected|anticipated)\\h+(?:[a-z]{3,10}\\h+)?(?:19|20)[0-9]{2}\\b");
    private static final Pattern ACTION=Pattern.compile("(?i)^\\s*(?:[•*\\-–—]\\s*|[0-9]{1,3}[.)]\\s*)?(?:built|developed|implemented|tested|designed|debugged|deployed|evaluated|measured|improved|optimized|automated|created|integrated|analyzed|validated|configured|resolved|organized|led|trained|documented|reduced|increased|migrated|refactored|conducted|collected|prepared|presented|assisted|collaborated|coordinated|supported|facilitated|mentored|served|operated|maintained|calibrated|fabricated|assembled|authored|wrote|reported|investigated|modeled|modelled|simulated|reviewed|tutored|volunteered|managed|produced|delivered|handled|analysed|organised|conduct|collect|prepare|present|assist|coordinate|support|maintain|operate|develop|build|test|design)\\b(?=\\s+[^\\r\\n]{0,150}[\\p{L}\\p{N}])");
    private static final Pattern RESULT=Pattern.compile("(?i)(?<![\\p{L}\\p{N}])[0-9]{1,7}(?:[.,][0-9]{1,3})?\\s*(?:%|milliseconds\\b|ms\\b|seconds?\\b|minutes?\\b|hours?\\b|users?\\b|records?\\b|tests?\\b|requests?\\b|samples?\\b|projects?\\b|pages?\\b|errors?\\b|datasets?\\b|participants?\\b|items?\\b|files?\\b|endpoints?\\b|experiments?\\b|measurements?\\b|specimens?\\b|surveys?\\b|sessions?\\b|students?\\b|customers?\\b|events?\\b|reports?\\b)");
    // Section-heading recognition is anchored to a standalone line. No arbitrary
    // body contains() matches, actual qualifications, issuer or identity inference.
    private static final String EDU="education|academic background|academics|qualifications|educational qualifications|academic qualifications|educational background";
    private static final String SKILLS="technical skills|skills|technical competencies|technologies|technical proficiencies|core competencies|skills and tools|skills & tools|lab skills|laboratory skills|professional skills";
    private static final String PROJECTS="projects|personal projects|academic projects|selected projects|technical projects|engineering projects|design projects|class projects|project experience|capstone projects";
    private static final String EXPERIENCE="experience|work experience|internship|internships|professional experience|relevant experience|employment|employment history|work history|career experience|practical experience|student employment";
    private static final String CERTS="certifications|certificates|licenses and certifications|courses and certifications|licenses & certifications|training & certifications|training and certifications|professional development|training";
    private static final String AWARDS="achievements|awards|honors|honours|awards and achievements|honors and awards|honours and awards|academic honors|scholarships|awards & honours";
    private static final String COMPETITIONS="hackathons|competitions|hackathons and competitions|hackathons & competitions|competitions and hackathons|contests|case competitions";
    private static final String ACTIVITIES="extracurricular|extracurricular activities|activities|leadership|volunteering|positions of responsibility|clubs and societies|student activities|community involvement";
    private static final String COURSEWORK="coursework|relevant coursework|additional coursework|selected coursework|academic coursework|relevant courses";
    private static final String RESEARCH="research|research experience|undergraduate research|academic research|research projects";
    private static final String LAB="laboratory experience|lab experience|laboratory work|lab work|practical laboratory experience|laboratory projects|fieldwork|field experience";
    private static final String THESIS="thesis|dissertation|capstone|capstone project|final year project|final-year project|graduation project";
    private static final String PUBLICATIONS="publications|selected publications|research publications|papers|journal articles|manuscripts";
    private static final String PRESENTATIONS="presentations|conference presentations|conference talks|poster presentations|posters|talks";
    private static final String INTERNSHIPS="internship|internships|internship experience|industrial training|industrial internship|industrial placement|co-op experience|apprenticeships";
    private static final String PART_TIME="part-time work|part time work|part-time experience|part time experience|part-time jobs|on-campus jobs|on campus jobs|campus employment|student employment";
    private static final String VOLUNTEERING="volunteering|volunteer work|volunteer experience|community service|service experience|community involvement|community engagement";
    private static final String LEADERSHIP="leadership|leadership experience|leadership and service|leadership & service|positions of responsibility|student leadership|responsibilities";
    private static final String LANGUAGES="languages|language skills|foreign languages|language proficiency|spoken languages";
    private static final String PORTFOLIO="portfolio|selected work|work samples|creative work|design portfolio";
    private static final String REFERENCES="references|referees";
    private static final String SECTION_BOUNDARY=String.join("|",EDU,SKILLS,PROJECTS,EXPERIENCE,CERTS,AWARDS,COMPETITIONS,ACTIVITIES,COURSEWORK,
        RESEARCH,LAB,THESIS,PUBLICATIONS,PRESENTATIONS,INTERNSHIPS,PART_TIME,VOLUNTEERING,LEADERSHIP,LANGUAGES,PORTFOLIO,REFERENCES,
        "summary|profile|objective|career objective|professional summary|contact|contact information|additional information|interests|research interests");
    private static final Pattern DEGREE=Pattern.compile("(?<![\\p{L}\\p{N}])(?:(?i:b\\.?\\h*tech\\.?|m\\.?\\h*tech\\.?|b\\.?\\h*sc\\.?|m\\.?\\h*sc\\.?|bca|mca|bba|mba|ph[.\\h-]?d\\.?|bachelor(?:'s|s)?\\h+(?:of|degree)|master(?:'s|s)?\\h+(?:of|degree)|doctorate|diploma|associate degree)|B\\.?E\\.?|B\\.?S\\.?|M\\.?S\\.?|B\\.?A\\.?|M\\.?A\\.?)(?![\\p{L}\\p{N}])");
    private static final Pattern INSTITUTION=Pattern.compile("(?i)\\b(?:university|college|institute|institution|school|polytechnic|academy)\\b");
    private static final Pattern EDUCATION_DATE=Pattern.compile("(?<![0-9])(?:19|20)[0-9]{2}(?![0-9])");
    private static final Pattern ACADEMIC_RESULT=Pattern.compile("(?i)\\b(?:cgpa|gpa|cpi|grade point average|percentage|aggregate marks)\\b[\\h:=\\-]{0,12}[0-9]{1,3}(?:\\.[0-9]{1,3})?(?![0-9.])");
    // Reuse the reviewed standalone headings for bounded contextual project cues.
    private static final Pattern PROJECT_HEADING=Pattern.compile("(?i)^(?:"+PROJECTS+")\\h*[:\\-–]?\\h*$");
    private static final Pattern SECTION_HEADING=Pattern.compile("(?i)^(?:"+SECTION_BOUNDARY+"|soft skills|personal details|contact details|workshops|technical summary|professional certifications|areas of expertise|hobbies|strengths|languages spoken|interpersonal skills)\\h*(?:[:\\-–]\\h*|:\\h*\\S.*)?$");
    static boolean projectHeading(String line){return PROJECT_HEADING.matcher(line).matches();}
    static boolean sectionBoundary(String line){return SECTION_HEADING.matcher(line).matches();}
    static boolean actionWording(String line){return ACTION.matcher(line).find();}
    static boolean numericResultWording(String line){return actionWording(line)&&RESULT.matcher(line).find();}
    private ResumeDocumentEvidence(){}
    static DocumentEvidence inspect(Resume resume){
        boolean present=resume!=null&&resume.getPdfBytes()!=null&&resume.getPdfBytes().length>0;
        String text=present?resume.getResumeText():null;
        boolean available=text!=null&&text.length()<=ResumeService.MAX_EXTRACTED_CHARS;
        boolean usable=available&&ResumeService.usableText(text);
        Integer pages=present?resume.getPageCount():null;
        if(pages!=null&&(pages<1||pages>10))pages=null;
        Integer usablePages=pages==null?null:resume.getPagesWithUsableText();
        if(usablePages!=null&&(usablePages<0||usablePages>pages||available&&(usablePages>0)!=usable))usablePages=null;
        List<String> lines=available?text.lines().map(String::strip).filter(l->!l.isEmpty()).toList():List.of();
        int actionLines=0,resultLines=0,repeatedLines=0;
        if(usable){
            Set<String> normalized=new HashSet<>();
            var recognizedHeading=Pattern.compile("(?i)^(?:"+SECTION_BOUNDARY+")\\h*[:\\-–]?\\h*$");
            for(String line:lines){
                // Only count visible line-start action wording and co-located number/unit hints.
                if(!recognizedHeading.matcher(line).matches()&&ACTION.matcher(line).find()){actionLines++;if(RESULT.matcher(line).find())resultLines++;}
                String key=line.toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
                if(key.length()>=24&&key.codePoints().anyMatch(Character::isLetter)
                    &&!EMAIL.matcher(key).find()&&!LINK.matcher(key).find()&&!normalized.add(key))repeatedLines++;
            }
        }
        List<EvidenceCheck> out=new ArrayList<>();
        out.add(check("usable_text","Extractable text",available,usable,"Letter-containing text was extracted from the PDF.","No letter-containing text was extracted.","Export a text-based PDF rather than a scanned image."));
        out.add(check("email","Email address shape",usable,usable&&EMAIL.matcher(text).find(),"An email-like pattern is present.","No email-like pattern was detected in available extracted text.","Check that your contact email is readable and correct."));
        out.add(check("phone","Phone number shape",usable,usable&&phone(text),"A phone-number-like pattern is present.","No phone-number-like pattern was detected in available extracted text; a phone number is optional.","If appropriate, verify the number in your own document."));
        out.add(check("link","Web link shape",usable,usable&&LINK.matcher(text).find(),"A web-link-like pattern is present; the destination was not opened or verified.","No recognized web-link pattern was detected in available extracted text; links are optional.","If relevant, include a valid public project or portfolio link."));
        String educationText=usable?educationContext(lines):"";
        boolean degree=usable&&DEGREE.matcher(educationText).find();
        out.add(heading("education","Education heading",usable,text,EDU,"Organize your education or training details under a clear heading when applicable."));
        out.add(check("degree","Degree or qualification wording",usable,degree,"Recognized degree or qualification wording occurs near education information; it was not verified.","No recognized degree or qualification wording was detected near education information.","If applicable, state your actual degree, training program or qualification."));
        out.add(check("institution","Institution-type wording",usable,usable&&INSTITUTION.matcher(educationText).find(),"An institution-type word appears near education information; the institution name was not verified.","No recognized institution-type word was detected near education information.","If relevant, give the accurate school, college, university or training provider name."));
        out.add(check("education_dates","Education date wording",usable,usable&&EDUCATION_DATE.matcher(educationText).find(),"Four-digit year wording appears near education information; dates and degree completion were not verified.","No four-digit year wording was detected near education information.","If appropriate, state actual study dates or expected completion; do not invent dates."));
        out.add(check("academic_results","Academic result wording",usable,usable&&ACADEMIC_RESULT.matcher(educationText).find(),"Recognized academic-result label and number wording occur near education information; no result was verified.","No recognized academic-result label and number were detected near education information; this detail is optional.","Include a truthful grade/result and scale only if useful or requested."));
        out.add(check("graduation","Graduation year wording",usable,usable&&(GRAD.matcher(text).find()||EDUCATION_EXPECTED.matcher(educationText).find()),"Graduation or expected-year wording appears near a four-digit year; the year was not verified.","No explicit graduation/expected-year wording was detected in available extracted text.","If relevant, state your actual expected graduation year."));
        out.add(heading("skills","Skills heading",usable,text,SKILLS,"Make genuine, relevant technical, practical or transferable skills easy to find."));
        out.add(heading("projects","Projects heading",usable,text,PROJECTS,"Describe actual projects and your own contribution if you have them."));
        out.add(heading("experience","Experience heading",usable,text,EXPERIENCE,"If you have relevant work, learning or practical experience, describe your own contribution."));
        out.add(heading("internships","Internships or industrial training heading",usable,text,INTERNSHIPS,"Include actual internship or industrial-training work when available; it is not mandatory."));
        out.add(heading("part_time_work","Part-time or campus work heading",usable,text,PART_TIME,"Describe relevant part-time or campus work if you have it."));
        out.add(heading("research","Research heading",usable,text,RESEARCH,"If relevant, explain the research question, method and your actual contribution."));
        out.add(heading("lab","Laboratory or fieldwork heading",usable,text,LAB,"If relevant, describe the experiment, apparatus, procedure or observations you actually worked on."));
        out.add(heading("thesis","Thesis or capstone heading",usable,text,THESIS,"If applicable, explain the problem, approach and your individual work."));
        out.add(heading("publications","Publications heading",usable,text,PUBLICATIONS,"List only actual publications or accurately labeled manuscript status, if relevant."));
        out.add(heading("presentations","Presentations heading",usable,text,PRESENTATIONS,"If applicable, state the actual presentation or poster and your contribution."));
        out.add(heading("certifications","Certifications heading",usable,text,CERTS,"Include relevant completed credentials or accurately labeled training only if you have them; verify issuer and credential details yourself."));
        out.add(heading("achievements","Achievements heading",usable,text,AWARDS,"Add meaningful, factual achievements if you have them."));
        out.add(heading("competitions","Competitions heading",usable,text,COMPETITIONS,"If applicable, describe your individual contribution and verified result."));
        out.add(heading("activities","Activities heading",usable,text,ACTIVITIES,"If useful, explain your actual responsibilities."));
        out.add(heading("volunteering","Volunteering or service heading",usable,text,VOLUNTEERING,"Describe genuine service or volunteering when relevant."));
        out.add(heading("leadership","Leadership heading",usable,text,LEADERSHIP,"If relevant, describe your own responsibilities and real outcomes."));
        out.add(check("coursework","Coursework label",usable,usable&&(hasHeading(text,COURSEWORK)||Pattern.compile("(?im)^\\h*(?:"+COURSEWORK+")\\h*:\\h*\\S").matcher(text).find()),
            "A recognized coursework heading or explicit coursework label is present; course content was not verified.","No recognized coursework heading or label was detected in available extracted text.","Optional: include relevant coursework or practical assignments you actually completed."));
        out.add(heading("languages","Language skills heading",usable,text,LANGUAGES,"If relevant, accurately state language skills and proficiency."));
        out.add(heading("portfolio","Portfolio heading",usable,text,PORTFOLIO,"Include relevant work samples or genuine portfolio links if available."));
        out.add(heading("references","References heading",usable,text,REFERENCES,"References are optional and often unnecessary on a Resume; share another person's details only when requested and authorized."));
        out.add(check("action_wording","Action-word lines",usable,actionLines>0,"Detected "+actionLines+" line(s) beginning with recognized action wording; actual contribution is not verified.","No recognized line-start action wording was detected in available extracted text.","Use accurate action verbs to explain what you actually did."));
        out.add(check("result_wording","Possible result wording",usable,resultLines>0,"Detected "+resultLines+" action-word line(s) with number/unit wording; outcomes were not verified.","No co-located action/number-unit wording was detected in available extracted text; valid qualitative outcomes may exist.","Describe real outcomes or testing evidence; use measurements only if known."));
        out.add(check("repeated_lines","Repeated substantive lines",usable,repeatedLines>0,"Detected "+repeatedLines+" repeated normalized text line(s); repetition may be intentional.","No exact repeated substantive line was detected in available extracted text.","Review repeated wording and remove accidental duplicates only."));
        out.add(check("layout","Visual formatting",false,false,"","","Inspect the original PDF for margins, fonts, reading order and visual clarity."));
        out.add(check("ats","Employer ATS or hiring assessment",false,false,"","","Employer-specific parsing, ranking, hiring probability and authenticity are not assessed."));
        if(usable&&pages!=null&&usablePages!=null&&usablePages<pages){
            out.replaceAll(c->"NOT_DETECTED".equals(c.status())?new EvidenceCheck(c.id(),c.label(),"NOT_ASSESSED",
                "No matching cue in available extracted text. Some pages did not yield letter-containing text; unseen content was not assessed.",c.action()):c);
        }
        return new DocumentEvidence(present,pages,usablePages,available?text.length():null,available?lines.size():null,
            usable?actionLines:null,usable?resultLines:null,usable?repeatedLines:null,List.copyOf(out));
    }
    private static boolean phone(String text){
        var m=PHONE.matcher(text);
        while(m.find()){
            String token=m.group(),digits=token.replaceAll("[^0-9]","");
            if(token.startsWith("+")&&digits.length()>=7&&digits.length()<=15||!token.startsWith("+")&&digits.length()==10)return true;
        }
        return false;
    }
    private static boolean hasHeading(String text,String alternatives){
        return Pattern.compile("(?im)^\\h*(?:"+alternatives+")\\h*[:\\-–]?\\h*$").matcher(text).find();
    }
    private static String educationContext(List<String> lines){
        var context=new StringBuilder();int remaining=0;
        var educationHeading=Pattern.compile("(?i)^(?:"+EDU+")\\h*[:\\-–]?\\h*$");
        var boundary=Pattern.compile("(?i)^(?:"+SECTION_BOUNDARY+")\\h*[:\\-–]?\\h*$");
        for(String line:lines){
            if(educationHeading.matcher(line).matches()){remaining=12;continue;}
            if(boundary.matcher(line).matches()){remaining=0;continue;}
            // Explicit degree+institution wording can be recognized even without heading.
            // No arbitrary "college" in a project bullet is classified as education.
            if(remaining>0||DEGREE.matcher(line).find()&&INSTITUTION.matcher(line).find()){
                if(context.length()+line.length()+1<=ResumeService.MAX_EXTRACTED_CHARS)context.append(line).append('\n');
            }
            if(remaining>0)remaining--;
        }
        return context.toString();
    }
    private static EvidenceCheck heading(String id,String label,boolean assess,String text,String alternatives,String action){
        boolean observed=assess&&hasHeading(text,alternatives);
        return check(id,label,assess,observed,"A recognized standalone heading is present; section content was not verified.","No matching standalone heading was detected in available extracted text.",action);
    }
    private static EvidenceCheck check(String id,String label,boolean assessed,boolean detected,String found,String absent,String action){
        return new EvidenceCheck(id,label,!assessed?"NOT_ASSESSED":detected?"OBSERVED":"NOT_DETECTED",
            !assessed?(id.equals("layout")||id.equals("ats")?"Outside this local text review.":"Usable bounded extracted text is required for this check."):detected?found:absent,action);
    }
}
