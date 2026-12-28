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
}
