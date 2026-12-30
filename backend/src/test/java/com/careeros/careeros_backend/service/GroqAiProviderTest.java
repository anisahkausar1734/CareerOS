package com.careeros.careeros_backend.service;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class GroqAiProviderTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private static AiCopilotProtocol.Prompt prompt(){
        var input=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"Explain SQL","ENGLISH",false,false));
        return AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,null);
    }
    private byte[] response(Map<String,Object> extra,String model,int input){
        Map<String,Object> msg=new HashMap<>(Map.of("role","assistant","content","{\"answer\":\"Practice queries.\",\"nextSteps\":[\"Try joins.\"],\"uncertainties\":[]}"));
        msg.putAll(extra);
        return mapper.writeValueAsBytes(Map.of("model",model,"choices",List.of(Map.of("finish_reason","stop","message",msg)),"usage",Map.of("prompt_tokens",input,"completion_tokens",20,"total_tokens",input+20)));
    }
    @Test void fixedRequestOneInvocationStrictSchemaAndNoTool(){
        AtomicInteger count=new AtomicInteger();
        var provider=new GroqAiProvider((key,body)->{
            count.incrementAndGet();var json=mapper.readTree(body);
            assertEquals(CentralAiPolicy.MODEL,json.get("model").asText());assertEquals("none",json.get("tool_choice").asText());assertFalse(json.has("tools"));
            assertFalse(json.has("reasoning_format"));assertFalse(json.get("include_reasoning").asBoolean());assertEquals("low",json.get("reasoning_effort").asText());assertEquals(1024,json.get("max_completion_tokens").asInt());assertTrue(json.get("response_format").get("json_schema").get("strict").asBoolean());
            assertFalse(body.contains(key));
            return new GroqAiProvider.HttpResult(200,response(Map.of(),CentralAiPolicy.MODEL,100));
        });
        assertEquals("Practice queries.",provider.call(CentralAiProtocolTest.config(),prompt()).answer().answer());assertEquals(1,count.get());
        assertEquals("https://api.groq.com/openai/v1/chat/completions",GroqAiProvider.ENDPOINT.toString());
    }
    @Test void rejectsUnexpectedToolsModelAndOversizedUsageAndNeverRetries(){
        for(Map<String,Object> bad:List.<Map<String,Object>>of(Map.of("tool_calls",List.of()),Map.of("executed_tools",List.of("unexpected")),Map.of("reasoning","private"))){
            AtomicInteger count=new AtomicInteger();var p=new GroqAiProvider((k,b)->{count.incrementAndGet();return new GroqAiProvider.HttpResult(200,response(bad,CentralAiPolicy.MODEL,100));});
            assertEquals(CentralAiProvider.Failure.INVALID_OUTPUT,assertThrows(CentralAiProvider.Unavailable.class,()->p.call(CentralAiProtocolTest.config(),prompt())).failure());assertEquals(1,count.get());
        }
        var wrong=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(200,response(Map.of(),"other-model",100)));
        assertEquals(CentralAiProvider.Failure.INVALID_OUTPUT,assertThrows(CentralAiProvider.Unavailable.class,()->wrong.call(CentralAiProtocolTest.config(),prompt())).failure());
        var over=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(200,response(Map.of(),CentralAiPolicy.MODEL,9000)));
        assertEquals(CentralAiProvider.Failure.RATE_LIMIT,assertThrows(CentralAiProvider.Unavailable.class,()->over.call(CentralAiProtocolTest.config(),prompt())).failure());
        var limited=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(429,"private error ignored".getBytes(StandardCharsets.UTF_8)));
        assertEquals(CentralAiProvider.Failure.RATE_LIMIT,assertThrows(CentralAiProvider.Unavailable.class,()->limited.call(CentralAiProtocolTest.config(),prompt())).failure());
        var unknown=new GroqAiProvider((k,b)->{throw new java.io.IOException("synthetic private transport detail");});
        assertEquals(CentralAiProvider.Failure.UNKNOWN,assertThrows(CentralAiProvider.Unavailable.class,()->unknown.call(CentralAiProtocolTest.config(),prompt())).failure());
    }
    @Test void completeEncodedEnvelopeExactBoundaryIncludesEscapesAndUtf8(){
        var config=CentralAiProtocolTest.config();var original=prompt();
        var empty=new AiCopilotProtocol.Prompt(original.input(),"","",original.fingerprint());
        int overhead=GroqAiProvider.requestBody(config,empty).getBytes(StandardCharsets.UTF_8).length;
        var exact=new AiCopilotProtocol.Prompt(original.input(),"","x".repeat(4096-overhead),original.fingerprint());
        assertEquals(4096,GroqAiProvider.requestBody(config,exact).getBytes(StandardCharsets.UTF_8).length);
        for(String content:List.of("x".repeat(4097-overhead), "\"".repeat(4096-overhead), "అ".repeat(4096-overhead))){
            var oversized=new AiCopilotProtocol.Prompt(original.input(),"",content,original.fingerprint());
            assertEquals(413,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->GroqAiProvider.requestBody(config,oversized)).getStatusCode().value());
            var calls=new AtomicInteger();var provider=new GroqAiProvider((k,b)->{calls.incrementAndGet();throw new AssertionError();});
            assertEquals(CentralAiProvider.Failure.REJECTED,assertThrows(CentralAiProvider.Unavailable.class,()->provider.call(config,oversized)).failure());assertEquals(0,calls.get());
        }
    }
    @Test void missingMalformedOrInconsistent2xxUsageIsAmbiguous(){
        for(Object invalid:List.of(Map.of(),Map.of("prompt_tokens",100,"completion_tokens",20),Map.of("prompt_tokens",100,"completion_tokens",20,"total_tokens",119),
                Map.of("prompt_tokens",100,"completion_tokens",20,"total_tokens",120,"completion_tokens_details",Map.of("reasoning_tokens",21)))){
            var root=(tools.jackson.databind.node.ObjectNode)mapper.readTree(response(Map.of(),CentralAiPolicy.MODEL,100));
            root.set("usage",mapper.valueToTree(invalid));
            var provider=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(200,mapper.writeValueAsBytes(root)));
            assertEquals(CentralAiProvider.Failure.UNKNOWN,assertThrows(CentralAiProvider.Unavailable.class,()->provider.call(CentralAiProtocolTest.config(),prompt())).failure());
        }
        var malformed=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(200,"invalid JSON".getBytes(StandardCharsets.UTF_8)));
        assertEquals(CentralAiProvider.Failure.UNKNOWN,assertThrows(CentralAiProvider.Unavailable.class,()->malformed.call(CentralAiProtocolTest.config(),prompt())).failure());
    }
    @Test void diagnosticsContainOnlyFixedCategoriesAndNeverPrivateDetails(){
        var logger=(ch.qos.logback.classic.Logger)org.slf4j.LoggerFactory.getLogger(GroqAiProvider.class);
        var sink=new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();sink.start();logger.addAppender(sink);
        try{
            var config=CentralAiProtocolTest.config();
            var rejected=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(400,mapper.writeValueAsBytes(Map.of("error",Map.of(
                "code","json_validate_failed","param","response_format","message","PRIVATE_ERROR_MESSAGE","failed_generation","PRIVATE_GENERATED_BODY")))));
            assertEquals(CentralAiProvider.Failure.REJECTED,assertThrows(CentralAiProvider.Unavailable.class,()->rejected.call(config,prompt())).failure());
            var unknownCode=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(403,mapper.writeValueAsBytes(Map.of("error",Map.of("code","PRIVATE_UNKNOWN_CODE","param","PRIVATE_UNKNOWN_PARAM")))));
            assertEquals(CentralAiProvider.Failure.REJECTED,assertThrows(CentralAiProvider.Unavailable.class,()->unknownCode.call(config,prompt())).failure());
            var length=(tools.jackson.databind.node.ObjectNode)mapper.readTree(response(Map.of(),CentralAiPolicy.MODEL,100));
            ((tools.jackson.databind.node.ObjectNode)length.get("choices").get(0)).put("finish_reason","length");
            var truncated=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(200,mapper.writeValueAsBytes(length)));
            assertEquals(CentralAiProvider.Failure.INVALID_OUTPUT,assertThrows(CentralAiProvider.Unavailable.class,()->truncated.call(config,prompt())).failure());
            for(var entry:Map.of(
                    AiCopilotProtocol.AnswerFailureReason.LIST_SHAPE_OR_LIMIT,Map.of("answer","Practice.","nextSteps",List.of("one","two","three","four"),"uncertainties",List.of()),
                    AiCopilotProtocol.AnswerFailureReason.TEXT_LENGTH,Map.of("answer","x".repeat(1801),"nextSteps",List.of(),"uncertainties",List.of()),
                    AiCopilotProtocol.AnswerFailureReason.DISALLOWED_TEXT,Map.of("answer","PRIVATE_OUTPUT private@example.test","nextSteps",List.of(),"uncertainties",List.of())).entrySet()){
                var p=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(200,response(Map.of("content",mapper.writeValueAsString(entry.getValue())),CentralAiPolicy.MODEL,100)));
                assertEquals(CentralAiProvider.Failure.INVALID_OUTPUT,assertThrows(CentralAiProvider.Unavailable.class,()->p.call(config,prompt())).failure());
                assertTrue(sink.list.get(sink.list.size()-1).getFormattedMessage().contains("answerReason="+entry.getKey().name()));
            }
            var transport=new GroqAiProvider((k,b)->{throw new java.io.IOException("PRIVATE_TRANSPORT_EXCEPTION");});
            assertEquals(CentralAiProvider.Failure.UNKNOWN,assertThrows(CentralAiProvider.Unavailable.class,()->transport.call(config,prompt())).failure());
            assertEquals(7,sink.list.size());
            assertTrue(sink.list.get(0).getFormattedMessage().contains("stage=HTTP_REJECTED httpStatus=400 providerCode=json_validate_failed providerParam=response_format"));
            assertTrue(sink.list.get(1).getFormattedMessage().contains("providerCode=OTHER_OR_ABSENT providerParam=OTHER_OR_ABSENT"));
            assertTrue(sink.list.get(2).getFormattedMessage().contains("stage=FINISH_LENGTH httpStatus=200"));
            for(var event:sink.list){String message=event.getFormattedMessage();assertFalse(message.contains("PRIVATE"));assertFalse(message.contains("private@example.test"));assertFalse(message.contains(config.key()));assertFalse(message.contains("Explain SQL"));assertNull(event.getThrowableProxy());}
        }finally{logger.detachAppender(sink);sink.stop();}
    }
    @Test void conciseFictionalGuidanceUsesExactPreviewAndKeepsValidationLimits(){
        var config=CentralAiProtocolTest.config();
        var input=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),
            "A fictional third-year CSE student knows basic Python. What three steps should they take to prepare for a backend internship?","ENGLISH",false,false));
        var preview=AiCopilotProtocol.prompt("fictional-owner",config.model(),input,null);
        String exactWire=GroqAiProvider.requestBody(config,preview);
        var valid=Map.of("answer","Start with Python and HTTP fundamentals, then build and test one small API.",
            "nextSteps",List.of("Practice SQL queries, joins and basic database design.","Build a small CRUD API using Python and document how it works.","Write tests and practice explaining your own implementation."),"uncertainties",List.of());
        var provider=new GroqAiProvider((k,b)->{
            assertEquals(exactWire,b);var body=mapper.readTree(b);
            assertEquals(preview.systemInstruction(),body.get("messages").get(0).get("content").asText());
            assertEquals(preview.userPayload(),body.get("messages").get(1).get("content").asText());
            assertTrue(b.getBytes(StandardCharsets.UTF_8).length<=4096);
            return new GroqAiProvider.HttpResult(200,response(Map.of("content",mapper.writeValueAsString(valid)),config.model(),333));
        });
        assertEquals(valid.get("nextSteps"),provider.call(config,preview).answer().nextSteps());
        var logger=(ch.qos.logback.classic.Logger)org.slf4j.LoggerFactory.getLogger(GroqAiProvider.class);
        var sink=new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();sink.start();logger.addAppender(sink);
        try{
            var fixtures=List.of(
                Map.of("answer","ok","nextSteps",List.of("x".repeat(201)),"uncertainties",List.of()),
                Map.of("answer","ok","nextSteps",List.of(),"uncertainties",List.of("hidden"+(char)0x200B+"format")),
                Map.of("answer","   ","nextSteps",List.of(),"uncertainties",List.of()));
            var categories=List.of("answerReason=TEXT_LENGTH answerField=NEXT_STEPS","answerReason=TEXT_CONTROL answerField=UNCERTAINTIES","answerReason=TEXT_BLANK answerField=ANSWER");
            for(int i=0;i<fixtures.size();i++){
                var invalid=fixtures.get(i);
                var fail=new GroqAiProvider((k,b)->new GroqAiProvider.HttpResult(200,response(Map.of("content",mapper.writeValueAsString(invalid)),config.model(),333)));
                assertEquals(CentralAiProvider.Failure.INVALID_OUTPUT,assertThrows(CentralAiProvider.Unavailable.class,()->fail.call(config,preview)).failure());
                assertTrue(sink.list.get(i).getFormattedMessage().contains(categories.get(i)));
                assertFalse(sink.list.get(i).getFormattedMessage().contains("hidden"));assertNull(sink.list.get(i).getThrowableProxy());
            }
        }finally{logger.detachAppender(sink);sink.stop();}
        assertEquals(7168,CentralAiPolicy.MINUTE_RESERVE);assertEquals(1024,CentralAiPolicy.MAX_COMPLETION);
    }
}
