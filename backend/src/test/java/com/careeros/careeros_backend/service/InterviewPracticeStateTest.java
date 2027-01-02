package com.careeros.careeros_backend.service;
import static org.junit.jupiter.api.Assertions.*;
import static com.careeros.careeros_backend.service.InterviewPracticeState.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
class InterviewPracticeStateTest {
    final InterviewPracticeBank bank=new InterviewPracticeBank();
    static Context context(){return normalize(new Context(null,"Mixed",null,null,null,null,null,null,null,null));}
    static Mutation mutation(String action,String question,String answer,String option,String review,Boolean mark,String note){return new Mutation(1L,action,question,answer,option,review,mark,note);}
    @Test void authoredCatalogHasNoPublicAnswerKeys(){
        var catalog=bank.publicCatalog();
        assertEquals(140,catalog.questions().size());assertEquals(24,catalog.questions().stream().filter(q->q.kind().equals("OBJECTIVE")).count());
        assertFalse(new ObjectMapper().writeValueAsString(catalog).contains("correctOption"));
        assertThrows(ResponseStatusException.class,()->bank.checkedIds(bank.version(),List.of("apt-pct-1","apt-pct-1")));
        assertThrows(ResponseStatusException.class,()->bank.checkedIds(bank.version(),List.of("fabricated-question")));
    }
    @Test void appendedObjectiveAndWrittenRecordsHaveSameLocalScoringRules(){
        var data=initial(bank.version(),"GUIDED",context(),List.of("apt-table-4","core-bio-1"));
        data=apply(data,mutation("ANSWER","apt-table-4",null,"2",null,null,null),bank);
        assertEquals("CORRECT",visibleResponses(data).get(0).objectiveResult());
        data=apply(data,mutation("CONTINUE",null,null,null,null,null,null),bank);
        data=apply(data,mutation("ANSWER","core-bio-1","Fictional explanation",null,null,null,null),bank);
        assertEquals("NOT_SCORED",visibleResponses(data).get(1).objectiveResult());
        assertEquals(1,summary(data).objectiveCorrect());
    }
    @Test void simulationHidesKeyUntilCompletionAndWrittenIsNeverScored(){
        var d=initial(bank.version(),"SIMULATION",context(),List.of("apt-pct-1","be-b1"));
        d=apply(d,mutation("ANSWER","apt-pct-1",null,"2",null,null,null),bank);
        assertNull(summary(d).objectiveCorrect());assertNull(visibleResponses(d).get(0).objectiveResult());
        d=apply(d,mutation("CONTINUE",null,null,null,null,null,null),bank);
        d=apply(d,mutation("ANSWER","be-b1","Fictional text",null,null,null,null),bank);
        assertEquals("NOT_SCORED",d.responses().get(1).objectiveResult());assertEquals(1,summary(d).writtenAnswered());
        d=apply(d,mutation("COMPLETE",null,null,null,null,null,null),bank);
        assertEquals(1,summary(d).objectiveCorrect());assertEquals("CORRECT",visibleResponses(d).get(0).objectiveResult());
        d=apply(d,mutation("REVIEW","be-b1",null,null,"CONFIDENT",null,null),bank);
        assertEquals(1,summary(d).selfReviewed());assertEquals("NOT_SCORED",d.responses().get(1).objectiveResult());
        assertEquals(d,decode(encode(d)));
        var completed=d;assertThrows(ResponseStatusException.class,()->apply(completed,mutation("ANSWER","be-b1","Changed",null,null,null,null),bank));
    }
    @Test void guidedSkipRevisitAndBookmarkRemainDistinct(){
        var d=initial(bank.version(),"GUIDED",context(),List.of("apt-pct-1","be-b1"));
        d=apply(d,mutation("SKIP","apt-pct-1",null,null,null,null,null),bank);
        assertEquals(1,summary(d).skipped());assertEquals(1,summary(d).unanswered());
        assertEquals(1,d.currentIndex());assertEquals("IN_PROGRESS",d.status());
        d=apply(d,mutation("NOTE","be-b1",null,null,null,null,"Practice notes"),bank);
        d=apply(d,mutation("BOOKMARK","be-b1",null,null,null,true,null),bank);
        d=apply(d,mutation("REVISIT","apt-pct-1",null,null,null,null,null),bank);
        d=apply(d,mutation("ANSWER","apt-pct-1",null,"1",null,null,null),bank);
        assertEquals(0,summary(d).objectiveCorrect());assertEquals(0,summary(d).skipped());assertTrue(d.responses().get(1).bookmarked());
    }
    @Test void skipMovesToNextUnansweredAndCompletesOnlyWhenNoneRemain(){
        var d=initial(bank.version(),"GUIDED",context(),List.of("be-b1","apt-pct-1","core-bio-1"));
        d=apply(d,mutation("REVISIT","apt-pct-1",null,null,null,null,null),bank);
        d=apply(d,mutation("ANSWER","apt-pct-1",null,"2",null,null,null),bank);
        d=apply(d,mutation("REVISIT","be-b1",null,null,null,null,null),bank);
        d=apply(d,mutation("NOTE","be-b1",null,null,null,null,"Private example"),bank);
        d=apply(d,mutation("BOOKMARK","be-b1",null,null,null,true,null),bank);
        d=apply(d,mutation("SKIP","be-b1",null,null,null,null,null),bank);
        assertEquals(2,d.currentIndex());assertEquals("Private example",d.responses().get(0).note());assertTrue(d.responses().get(0).bookmarked());
        assertEquals("ANSWERED",d.responses().get(1).state());
        var advanced=d;
        assertThrows(ResponseStatusException.class,()->apply(advanced,mutation("SKIP","be-b1",null,null,null,null,null),bank));
        d=apply(d,mutation("SKIP","core-bio-1",null,null,null,null,null),bank);
        assertEquals("COMPLETED",d.status());assertEquals(0,summary(d).unanswered());assertEquals(2,summary(d).skipped());
        assertEquals(1,summary(d).answered());assertEquals(1,summary(d).savedNoteCount());assertEquals(d,decode(encode(d)));
        var completed=d;
        assertThrows(ResponseStatusException.class,()->apply(completed,mutation("SKIP","core-bio-1",null,null,null,null,null),bank));
    }
    @Test void lastPositionWrapsToEarlierUnansweredAndSingleQuestionSimulationCompletes(){
        var d=initial(bank.version(),"GUIDED",context(),List.of("be-b1","apt-pct-1","core-bio-1"));
        d=apply(d,mutation("REVISIT","core-bio-1",null,null,null,null,null),bank);
        d=apply(d,mutation("SKIP","core-bio-1",null,null,null,null,null),bank);
        assertEquals("IN_PROGRESS",d.status());assertEquals(0,d.currentIndex());assertEquals(2,summary(d).unanswered());
        d=apply(d,mutation("REVISIT","core-bio-1",null,null,null,null,null),bank);
        var revisited=d;
        assertThrows(ResponseStatusException.class,()->apply(revisited,mutation("SKIP","core-bio-1",null,null,null,null,null),bank));
        d=apply(d,mutation("ANSWER","core-bio-1","Fictional revised explanation",null,null,null,null),bank);
        assertEquals(0,summary(d).skipped());
        var single=initial(bank.version(),"SIMULATION",context(),List.of("apt-pct-1"));
        single=apply(single,mutation("SKIP","apt-pct-1",null,null,null,null,null),bank);
        assertEquals("COMPLETED",single.status());assertEquals(1,summary(single).skipped());
        assertEquals(0,summary(single).objectiveAnswered());assertNull(single.responses().get(0).objectiveResult());
    }
    @Test void savedNoteCountReflectsOnlyCurrentNotesAndSurvivesRoundTrip(){
        var d=initial(bank.version(),"GUIDED",context(),List.of("apt-pct-1","be-b1"));
        assertEquals(0,summary(d).savedNoteCount());
        d=apply(d,mutation("NOTE","be-b1",null,null,null,null,"  Fictional revision  "),bank);
        assertEquals(1,summary(d).savedNoteCount());
        assertNull(d.responses().get(0).note());
        assertEquals("Fictional revision",d.responses().get(1).note());
        d=apply(d,mutation("COMPLETE",null,null,null,null,null,null),bank);
        d=decode(encode(d));
        assertEquals(1,summary(d).savedNoteCount());
        d=apply(d,mutation("NOTE","be-b1",null,null,null,null,"   "),bank);
        assertNull(d.responses().get(1).note());
        assertEquals(0,summary(d).savedNoteCount());
    }
    @Test void strictJsonRejectsClientScoresAndRawDocumentContext(){
        var mapper=new ObjectMapper();
        for(String bad:List.of("{\"expectedRevision\":1,\"action\":\"ANSWER\",\"score\":100}","{\"expectedRevision\":1,\"action\":\"BOOKMARK\",\"bookmark\":\"true\"}"))
            assertThrows(ResponseStatusException.class,()->validateRequest(mapper.readTree(bad),false));
        assertThrows(ResponseStatusException.class,()->validateRequest(mapper.readTree("{\"operationId\":\"x\",\"mode\":\"GUIDED\",\"bankVersion\":\"v\",\"context\":{\"level\":\"Mixed\",\"resumeText\":\"private\"},\"questionIds\":[\"be-b1\"]}"),true));
        assertThrows(ResponseStatusException.class,()->normalize(new Context(null,"Mixed",null,null,null,"round",null,null,null,null)));
    }
}
