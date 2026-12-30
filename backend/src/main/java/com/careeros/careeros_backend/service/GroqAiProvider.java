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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private static final Logger LOG=LoggerFactory.getLogger(GroqAiProvider.class);
    enum Stage { CONFIG,REQUEST_ENVELOPE,TRANSPORT,NO_RESPONSE,HTTP_RATE_LIMIT,HTTP_REJECTED,HTTP_UNEXPECTED,RESPONSE_BODY,RESPONSE_JSON,USAGE,CHOICE_SHAPE,MODEL_MISMATCH,TOOL_OUTPUT,FINISH_LENGTH,FINISH_OTHER,MESSAGE_SHAPE,REASONING_OUTPUT,ANSWER_VALIDATION }
    // Only these exact fixed categories may leave the adapter. Never log an error
    // message, failed_generation, prompt, response, key, URL, ID or exception.
    private static final Set<String> ERROR_CODES=Set.of("invalid_request_error","invalid_api_key","model_not_found","model_decommissioned","json_validate_failed","rate_limit_exceeded","tool_use_failed","insufficient_quota");
    private static final Set<String> ERROR_PARAMS=Set.of("model","messages","response_format","tool_choice","tools","include_reasoning","reasoning_format","reasoning_effort","max_completion_tokens");
    private static String allowed(JsonNode value,Set<String> choices){
        if(value!=null&&value.isTextual()&&choices.contains(value.asText()))return value.asText();
        return "OTHER_OR_ABSENT";
    }
    private static Unavailable fail(Failure failure,Stage stage,int status){return fail(failure,stage,status,null,null,null);}
    private static Unavailable fail(Failure failure,Stage stage,int status,byte[] errorBody,AiCopilotProtocol.AnswerFailureReason reason,AiCopilotProtocol.AnswerField field){
        String code="OTHER_OR_ABSENT",param="OTHER_OR_ABSENT";
        if(errorBody!=null&&errorBody.length<=MAX_RESPONSE){
            try{var root=JSON.readTree(errorBody);var error=root==null?null:root.get("error");if(error!=null&&error.isObject()){
                code=allowed(error.get("code"),ERROR_CODES);param=allowed(error.get("param"),ERROR_PARAMS);
            }}catch(RuntimeException ignored){/* no raw error details */}
        }
        LOG.warn("External AI adapter failure: category={} stage={} httpStatus={} providerCode={} providerParam={} answerReason={} answerField={}",
            failure,stage,status>=100&&status<=599?Integer.toString(status):"NONE",code,param,reason==null?"NONE":reason.name(),field==null?"NONE":field.name());
        return new Unavailable(failure);
    }
    @Override public Result call(CentralAiPolicy.Configuration config,AiCopilotProtocol.Prompt prompt){
        if(config==null||!CentralAiPolicy.MODEL.equals(config.model()))throw fail(Failure.REJECTED,Stage.CONFIG,0);
        final String body;
        try{body=requestBody(config,prompt);}catch(ResponseStatusException tooLarge){throw fail(Failure.REJECTED,Stage.REQUEST_ENVELOPE,0);}
        final HttpResult wire;
        try{wire=transport.send(config.key(),body);}
        catch(Exception failed){throw fail(Failure.UNKNOWN,Stage.TRANSPORT,0);}
        if(wire==null)throw fail(Failure.UNKNOWN,Stage.NO_RESPONSE,0);
        int status=wire.status();
        if(status==429)throw fail(Failure.RATE_LIMIT,Stage.HTTP_RATE_LIMIT,status,wire.body(),null,null);
        if(status<200||status>=300){
            boolean rejected=status>=400&&status<500;
            throw fail(rejected?Failure.REJECTED:Failure.UNKNOWN,rejected?Stage.HTTP_REJECTED:Stage.HTTP_UNEXPECTED,status,wire.body(),null,null);
        }
        final JsonNode parsed;
        if(wire.body()==null||wire.body().length>MAX_RESPONSE)throw fail(Failure.UNKNOWN,Stage.RESPONSE_BODY,status);
        try{parsed=JSON.readTree(wire.body());if(parsed==null||!parsed.isObject())throw new IllegalArgumentException();}
        catch(RuntimeException malformed){throw fail(Failure.UNKNOWN,Stage.RESPONSE_JSON,status);}
        final int[] charged;
        try{charged=usage(parsed.get("usage"));}
        catch(Unavailable known){throw fail(known.failure(),Stage.USAGE,status);}
        try{
            JsonNode choices=parsed.get("choices");
            if(choices==null||!choices.isArray()||choices.size()!=1)throw fail(Failure.INVALID_OUTPUT,Stage.CHOICE_SHAPE,status);
            JsonNode choice=choices.get(0),message=choice.get("message");
            if(!config.model().equals(parsed.path("model").asText()))throw fail(Failure.INVALID_OUTPUT,Stage.MODEL_MISMATCH,status);
            if(present(parsed,"executed_tools")||present(parsed,"tool_calls")||present(choice,"executed_tools")||present(choice,"tool_calls"))throw fail(Failure.INVALID_OUTPUT,Stage.TOOL_OUTPUT,status);
            String finish=choice.path("finish_reason").asText();
            if(!"stop".equals(finish))throw fail(Failure.INVALID_OUTPUT,"length".equals(finish)?Stage.FINISH_LENGTH:Stage.FINISH_OTHER,status);
            if(message==null||!message.isObject()||!"assistant".equals(message.path("role").asText())||message.get("content")==null||!message.get("content").isTextual())
                throw fail(Failure.INVALID_OUTPUT,Stage.MESSAGE_SHAPE,status);
            if(present(message,"tool_calls")||present(message,"executed_tools")||present(message,"function_call"))throw fail(Failure.INVALID_OUTPUT,Stage.TOOL_OUTPUT,status);
            if(present(message,"reasoning"))throw fail(Failure.INVALID_OUTPUT,Stage.REASONING_OUTPUT,status);
            return new Result(AiCopilotProtocol.decodeAnswer(message.get("content").asText()),charged[0],charged[1]);
        }catch(Unavailable known){throw known;}
        catch(AiCopilotProtocol.InvalidAnswer invalid){throw fail(Failure.INVALID_OUTPUT,Stage.ANSWER_VALIDATION,status,null,invalid.failureReason(),invalid.failureField());}
        catch(RuntimeException invalid){throw fail(Failure.INVALID_OUTPUT,Stage.CHOICE_SHAPE,status);}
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
