package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Conservative, local input quality only: an acknowledgment is not verification
 * of an employer, location, occupation or applicant qualification. */
final class OpportunityManualInputQuality {
    private OpportunityManualInputQuality(){}
    private static final Pattern NOISE_LABEL=Pattern.compile("(?i)[bcdfghjklmnpqrstvwxz]{6,}|([a-z])\\1{5,}");
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}+#./'-]*");
    private static final Set<String> GENERIC=Set.of("required","requirements","skills","qualifications","eligibility","preferred","mandatory","minimum","must","have","job","description","opportunity","details","please","enter","paste","test","none","unknown","na","n","a","the","and","or","of","to","for","in","is","are","be");

    static String label(String raw,String name,boolean required,boolean confirmed){
        String value=ApplicationLifecycle.label(raw,150,required);
        if(value==null)return null;
        // A genuinely unfamiliar phonetic/written name is allowed after explicit
        // confirmation. Uppercase acronyms and non-Latin labels are not guessed.
        if(!confirmed&&value.matches("[A-Za-z]+")&&!value.equals(value.toUpperCase(Locale.ROOT))&&NOISE_LABEL.matcher(value).find())
            throw PrivateRecordValidation.bad("Check the "+name.toLowerCase(Locale.ROOT)+" against the actual opportunity or confirm the custom details.");
        return value;
    }
    static String requirements(String raw){
        String text=ApplicationLifecycle.multiline(raw,5000);
        if(text==null)return null; // explicit clear is supported
        var words=WORD.matcher(text);
        while(words.find()){
            String word=words.group(), key=word.toLowerCase(Locale.ROOT).replaceAll("[+#./'-]+$","");
            if(GENERIC.contains(key)||key.matches("^[0-9]+$")||key.matches("(?i).*(.)\\1{4,}.*"))continue;
            if(RoleSkillRubric.isKnownSkill(word)||word.matches("[A-Z][A-Z0-9+#.-]{1,11}"))return text;
            if(key.matches("[a-z]+")){
                if(key.length()>=2&&key.matches(".*[aeiouy].*")&&!NOISE_LABEL.matcher(key).find())return text;
            }else if(word.length()>=2&&word.codePoints().anyMatch(Character::isLetter))return text;
        }
        throw PrivateRecordValidation.bad("Enter actual documented skills, eligibility or responsibilities rather than placeholder or unclear text.");
    }
}
