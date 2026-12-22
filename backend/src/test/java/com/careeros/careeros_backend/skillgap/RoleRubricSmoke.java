package com.careeros.careeros_backend.skillgap;
import java.util.List;
public final class RoleRubricSmoke {
    private static void expect(boolean value,String label){if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        var ai=RoleSkillRubric.resolve(" AI / ML Engineer ").orElseThrow();
        var a=RoleSkillRubric.evaluate(ai,List.of("Python"," python ","SQL","JavaScript","Machine Learning"));
        expect(a.points()==6&&a.possible()==19&&a.score()==32,"AI weighted coverage");
        expect(a.current().size()==4 && a.matched().size()==3 && a.unmapped().equals(List.of("JavaScript")),"normalize/de-duplicate and retain unmapped");
        expect(a.foundationGaps().get(0).equals("Git"),"prioritize foundation gaps");
        var backend=RoleSkillRubric.resolve("Backend Developer").orElseThrow();
        var b=RoleSkillRubric.evaluate(backend,List.of("Java","SQL","Git","REST API","DSA","Testing","MySQL","Docker"));
        expect(b.points()==15&&b.possible()==19&&b.score()==79,"backend weighted coverage and aliases");
        expect(b.foundationGaps().isEmpty() && b.laterGaps().size()==4,"separate foundation and later gaps");
        var c=RoleSkillRubric.evaluate(backend,List.of("JavaScript"));
        expect(c.score()==0 && c.unmapped().contains("JavaScript"),"JavaScript is not Java or backend runtime");
        expect(RoleSkillRubric.resolve("unsupported fantasy role").isEmpty(),"unknown role is not guessed");
        expect(RoleSkillRubric.normalizeDeclared(java.util.Arrays.asList(" ",null)).isEmpty(),"empty declared skills recognized");
        expect(RoleSkillRubric.resolve("Full Stack Developer").isPresent(),"role aliases");
        var full=RoleSkillRubric.evaluate(RoleSkillRubric.resolve("Full Stack Developer").orElseThrow(),List.of("JavaScript"));
        expect(full.points()==2,"one frontend language does not also imply backend runtime");
        System.out.println("RoleRubricSmoke: 10 deterministic assertions passed");
    }
}
