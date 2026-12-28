package com.careeros.careeros_backend.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/** Private display basename only. Never used as a path, URL or response header. */
public final class ResumeFileNames {
    private static final String FALLBACK="resume.pdf";
    private static final Set<String> RESERVED=Set.of("con","prn","aux","nul","com1","com2","com3","com4","com5","com6","com7","com8","com9","lpt1","lpt2","lpt3","lpt4","lpt5","lpt6","lpt7","lpt8","lpt9");
    private ResumeFileNames(){}
    public static String safe(String original){
        if(original==null||original.isBlank()||original.length()>1024)return FALLBACK;
        String value=Normalizer.normalize(original,Normalizer.Form.NFKC).replace('\\','/');
        value=value.substring(value.lastIndexOf('/')+1).strip();
        if(value.matches("(?s)^[a-zA-Z]:.*"))value=value.substring(2).strip();
        if(value.toLowerCase(Locale.ROOT).matches("(?s).*(?:%2f|%5c).*$"))return FALLBACK;
        if(!value.toLowerCase(Locale.ROOT).endsWith(".pdf"))return FALLBACK;
        String stem=value.substring(0,value.length()-4);
        StringBuilder clean=new StringBuilder();
        for(int cp:stem.codePoints().toArray()){
            int type=Character.getType(cp);
            if(Character.isISOControl(cp)||type==Character.FORMAT||type==Character.SURROGATE)continue;
            if(Character.isLetterOrDigit(cp)||type==Character.NON_SPACING_MARK||type==Character.COMBINING_SPACING_MARK||" ._-()".indexOf(cp)>=0)
                clean.appendCodePoint(cp);
            else clean.append('_');
            if(clean.length()>=110)break;
        }
        String name=clean.toString().strip().replaceAll("^[. ]+|[. ]+$","");
        if(name.isBlank()||name.codePoints().noneMatch(Character::isLetterOrDigit)||RESERVED.contains(name.toLowerCase(Locale.ROOT).split("\\.",2)[0]))return FALLBACK;
        return name+".pdf";
    }
}
