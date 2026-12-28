package com.careeros.careeros_backend.service;

import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.Flow;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** Fixed official HTTPS chat-completions endpoint. One request, no redirects,
 * no external model lookup, tools or arbitrary URL, bounded body and timeout. */
@Component
public class GroqAiProvider implements CentralAiProvider {
    static final URI ENDPOINT=URI.create("https://api.groq.com/openai/v1/chat/completions");
    private static final int MAX_RESPONSE=32768;
    private static final JsonMapper JSON=JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
    interface Transport { HttpResult send(String key,String body) throws Exception; }
    record HttpResult(int status,byte[] body){@Override public String toString(){return "AI HTTP result[redacted]";}}
    private final Transport transport;
    public GroqAiProvider(){this(new FixedTransport());}
    GroqAiProvider(Transport transport){this.transport=transport;}
    @Override public Result call(CentralAiPolicy.Configuration config,AiCopilotProtocol.Prompt prompt){
        if(config==null||!CentralAiPolicy.MODEL.equals(config.model()))throw new Unavailable(Failure.REJECTED);
        final String body;
        try{body=requestBody(config,prompt);}catch(ResponseStatusException tooLarge){throw new Unavailable(Failure.REJECTED);}
        final HttpResult wire;
        try{wire=transport.send(config.key(),body);}
        catch(Exception failed){throw new Unavailable(Failure.UNKNOWN);}
        if(wire==null)throw new Unavailable(Failure.UNKNOWN);
        if(wire.status()==429)throw new Unavailable(Failure.RATE_LIMIT);
        if(wire.status()<200||wire.status()>=300)throw new Unavailable(wire.status()>=400&&wire.status()<500?Failure.REJECTED:Failure.UNKNOWN);
        final JsonNode parsed;
        final int[] charged;
        try{
            if(wire.body()==null||wire.body().length>MAX_RESPONSE)throw new Unavailable(Failure.UNKNOWN);
            parsed=JSON.readTree(wire.body());
            if(parsed==null||!parsed.isObject())throw new Unavailable(Failure.UNKNOWN);
            charged=usage(parsed.get("usage"));
        }catch(Unavailable known){throw known;}catch(RuntimeException malformed){throw new Unavailable(Failure.UNKNOWN);}
        try{
            JsonNode choices=parsed.get("choices");
            if(choices==null||!choices.isArray()||choices.size()!=1)throw new IllegalArgumentException();
            JsonNode choice=choices.get(0),message=choice.get("message");
            if(!config.model().equals(parsed.path("model").asText())||present(parsed,"executed_tools")||present(parsed,"tool_calls")||present(choice,"executed_tools")||present(choice,"tool_calls"))throw new IllegalArgumentException();
            if(!"stop".equals(choice.path("finish_reason").asText())||message==null||!message.isObject()||
                !"assistant".equals(message.path("role").asText())||message.get("content")==null||!message.get("content").isTextual()||
                present(message,"tool_calls")||present(message,"executed_tools")||present(message,"function_call")||present(message,"reasoning"))throw new IllegalArgumentException();
            int input=charged[0],output=charged[1];
            return new Result(AiCopilotProtocol.decodeAnswer(message.get("content").asText()),input,output);
        }catch(Unavailable known){throw known;}catch(RuntimeException invalid){throw new Unavailable(Failure.INVALID_OUTPUT);}
    }
    private static boolean present(JsonNode node,String key){JsonNode value=node.get(key);return value!=null&&!value.isNull();}
    private static int token(JsonNode usage,String key){JsonNode n=usage==null?null:usage.get(key);if(n==null||!n.isIntegralNumber()||!n.canConvertToInt()||n.asInt()<0)throw new IllegalArgumentException();return n.asInt();}
    /** Missing/inconsistent usage after a 2xx is ambiguous for the shared budget,
     * even when the content is otherwise valid. Completion includes reasoning. */
    private static int[] usage(JsonNode usage){
        try{
            int input=token(usage,"prompt_tokens"),output=token(usage,"completion_tokens");
            if(input>CentralAiPolicy.INPUT_RESERVE||output>CentralAiPolicy.OUTPUT_RESERVE)throw new Unavailable(Failure.RATE_LIMIT);
            if(token(usage,"total_tokens")!=input+output)throw new IllegalArgumentException();
            var details=usage.get("completion_tokens_details");
            if(details!=null&&!details.isNull()){
                if(!details.isObject())throw new IllegalArgumentException();
                if(present(details,"reasoning_tokens")&&token(details,"reasoning_tokens")>output)throw new IllegalArgumentException();
            }
            return new int[]{input,output};
        }catch(Unavailable limit){throw limit;}catch(RuntimeException inconsistent){throw new Unavailable(Failure.UNKNOWN);}
    }
    static ResponseStatusException tooLarge(){return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"The selected AI request exceeds the safe free-tier envelope. Shorten your question or summary, or select fewer context items and preview again.");}
    static String requestBody(CentralAiPolicy.Configuration config,AiCopilotProtocol.Prompt prompt){return requestBody(config.model(),prompt);}
    static String requestBody(String model,AiCopilotProtocol.Prompt prompt){
        if(!CentralAiPolicy.MODEL.equals(model)||prompt==null)throw AiCopilotProtocol.invalid();
        Map<String,Object> properties=Map.of(
            "answer",Map.of("type","string"),
            "nextSteps",Map.of("type","array","items",Map.of("type","string")),
            "uncertainties",Map.of("type","array","items",Map.of("type","string")));
        Map<String,Object> schema=Map.of("type","object","properties",properties,"required",List.of("answer","nextSteps","uncertainties"),"additionalProperties",false);
        // Exact same serializer and full envelope at preview, rebuild and HTTP.
        // Count escaped JSON, response schema, UTF-8, options, not only prompts.
        String body=JSON.writeValueAsString(Map.of("model",model,"messages",List.of(Map.of("role","system","content",prompt.systemInstruction()),Map.of("role","user","content",prompt.userPayload())),
            "max_completion_tokens",CentralAiPolicy.MAX_COMPLETION,"tool_choice","none","include_reasoning",false,"reasoning_effort","low",
            "response_format",Map.of("type","json_schema","json_schema",Map.of("name","career_copilot","strict",true,"schema",schema))));
        if(body.getBytes(StandardCharsets.UTF_8).length>CentralAiPolicy.MAX_WIRE_BYTES)throw tooLarge();
        return body;
    }
    private static final class FixedTransport implements Transport{
        private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
        @Override public HttpResult send(String key,String body)throws Exception{
            HttpRequest request=HttpRequest.newBuilder(ENDPOINT).timeout(Duration.ofSeconds(20)).header("Authorization","Bearer "+key)
                .header("Content-Type","application/json").header("Accept","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body,StandardCharsets.UTF_8)).build();
            CompletableFuture<HttpResponse<byte[]>> future=client.sendAsync(request,info->new LimitedBody(MAX_RESPONSE));
            try{var response=future.get(22,TimeUnit.SECONDS);return new HttpResult(response.statusCode(),response.body());}
            catch(Exception failed){future.cancel(true);throw failed;}
        }
    }
    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]>{
        private final CompletableFuture<byte[]> done=new CompletableFuture<>();
        private final ByteArrayOutputStream out=new ByteArrayOutputStream();
        private final int max;private Flow.Subscription subscription;
        LimitedBody(int max){this.max=max;}
        @Override public CompletionStage<byte[]> getBody(){return done;}
        @Override public void onSubscribe(Flow.Subscription value){subscription=value;value.request(1);}
        @Override public void onNext(List<ByteBuffer> buffers){
            try{
                for(ByteBuffer buffer:buffers){
                    int n=buffer.remaining();if(n>max-out.size())throw new IllegalStateException("AI response exceeds size");
                    byte[] bytes=new byte[n];buffer.get(bytes);out.writeBytes(bytes);
                }
                subscription.request(1);
            }catch(RuntimeException failure){subscription.cancel();done.completeExceptionally(failure);}
        }
        @Override public void onError(Throwable error){done.completeExceptionally(new IllegalStateException("AI body unavailable"));}
        @Override public void onComplete(){done.complete(out.toByteArray());}
    }
}
