package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Temporary document review. Only an explicitly requested name cue reads the
 * owner's projected display name. No repository writes, cache, derivatives or raw output. */
@Service
@RequiredArgsConstructor
public class ResumePreviewService {
    private final StudentProfileRepository profiles;
    public enum NameCue {LIKELY_MATCH,NO_MATCH,UNCERTAIN,NOT_REQUESTED}
    public record Preview(LocalResumeReviewService.Review review,NameCue nameCue){}
    private static final Pattern TOKEN=Pattern.compile("[\\p{L}][\\p{L}\\p{M}]*(?:[-'][\\p{L}][\\p{L}\\p{M}]*)*");
    private static final Set<String> GENERIC=Set.of("resume","cv","curriculum vitae","professional resume","student resume");
    private static final Set<String> NON_NAMES=Set.of("resume","cv","curriculum","vitae","profile","education","skills","projects","experience","internship","summary","objective","contact","certifications","achievements","engineer","developer","analyst","scientist","student","manager","designer","assistant","professional","software","backend","frontend","fullstack","portfolio");

    public Preview preview(String email,MultipartFile file,String rawRole,String rawStage,String rawNameCheck){
        var owner=OwnerScope.require(email);
        String role=role(rawRole),stage=stage(rawStage);
        boolean check=rawNameCheck!=null&&rawNameCheck.equals("true");
        if(rawNameCheck!=null&&!Set.of("true","false").contains(rawNameCheck))throw bad();
        var parsed=ResumePdfExtractor.parse(file,check);
        try{
            // This in-memory record is never passed to a repository/serializer; no uploadedAt
            // and no account profile/goal/skills are involved in the review calculation.
            var transientPdf=Resume.builder().pdfBytes(parsed.bytes()).resumeText(parsed.text())
                .pageCount(parsed.pageCount()).pagesWithUsableText(parsed.pagesWithUsableText()).build();
            var report=LocalResumeReviewService.reviewDocument(transientPdf,null,role,stage);
            NameCue cue=check?compareName(ownName(owner),parsed.firstPageHeader()):NameCue.NOT_REQUESTED;
            return new Preview(report,cue);
        }finally{Arrays.fill(parsed.bytes(),(byte)0);}
    }
    private String ownName(OwnerScope.Identity owner){
        Optional<StudentProfile> row=profiles.findNameForOwner(owner.email(),owner.accountId())
            .filter(p->owner.email().equals(p.getEmail())&&owner.accountId().equals(p.getOwnerAccountId()));
        if(row.isEmpty()&&owner.legacyUnboundAllowed())row=profiles.findNameForOwner(owner.email(),null)
            .filter(p->owner.email().equals(p.getEmail())&&p.getOwnerAccountId()==null);
        return row.map(StudentProfile::getFullName).orElse(null);
    }
    private static String clean(String value){
        return Normalizer.normalize(value,Normalizer.Form.NFKC).replace('’','\'').replace('‘','\'')
            .replace('‐','-').replace('‑','-').replaceAll("[\\p{Z}\\s]+"," ").strip();
    }
    private static String plausibleName(String raw){
        if(raw==null||raw.length()>150||raw.codePoints().anyMatch(Character::isISOControl))return null;
        String normalized=clean(raw).toLowerCase(Locale.ROOT);
        String[] words=normalized.split(" ");
        if(words.length<2||words.length>5)return null; // Mononyms/initials are uncertain.
        for(String word:words)if(!TOKEN.matcher(word).matches()||word.codePoints().filter(Character::isLetter).count()<2||NON_NAMES.contains(word))return null;
        return normalized;
    }
    static NameCue compareName(String ownName,List<String> header){
        String expected=plausibleName(ownName);
        if(expected==null||header==null||header.isEmpty())return NameCue.UNCERTAIN;
        int i=0;
        // Ignore at most one conventional document title; never search later body lines.
        if(GENERIC.contains(clean(header.get(0)).toLowerCase(Locale.ROOT)))i++;
        if(i>=header.size())return NameCue.UNCERTAIN;
        String first=header.get(i),candidate=plausibleName(first);
        if(candidate==null)return NameCue.UNCERTAIN;
        if(expected.equals(candidate))return NameCue.LIKELY_MATCH;
        // A different plausible capitalized header is a tentative mismatch, not an
        // inferred identity. Lowercase or weak/ambiguous formatting remains uncertain.
        if(clean(first).codePoints().anyMatch(Character::isUpperCase))return NameCue.NO_MATCH;
        return NameCue.UNCERTAIN;
    }
    private static String role(String raw){
        if(raw==null)return "";
        if(raw.length()>80||raw.codePoints().anyMatch(Character::isISOControl))throw bad();
        if(raw.isBlank())return "";
        return RoleSkillRubric.resolve(raw).orElseThrow(ResumePreviewService::bad).label();
    }
    private static String stage(String raw){
        if(raw==null)return "Unknown";
        if(raw.length()>30||raw.codePoints().anyMatch(Character::isISOControl))throw bad();
        if(raw.isBlank())return "Unknown";
        return switch(raw.strip().toLowerCase(Locale.ROOT)){
            case "unknown" -> "Unknown";
            case "1st year","first year" -> "1st Year";
            case "2nd year","second year" -> "2nd Year";
            case "3rd year","third year" -> "3rd Year";
            case "4th year","fourth year","final year" -> "4th Year";
            default -> throw bad();
        };
    }
    private static ResponseStatusException bad(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose valid temporary review options.");}
}
