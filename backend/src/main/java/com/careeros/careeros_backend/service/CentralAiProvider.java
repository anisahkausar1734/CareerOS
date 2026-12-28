package com.careeros.careeros_backend.service;
public interface CentralAiProvider {
    enum Failure { RATE_LIMIT,REJECTED,INVALID_OUTPUT,UNKNOWN }
    record Result(AiCopilotProtocol.Answer answer,int inputTokens,int outputTokens){}
    class Unavailable extends RuntimeException {
        private final Failure failure;
        Unavailable(Failure failure){super("External AI response unavailable");this.failure=failure;}
        Failure failure(){return failure;}
    }
    Result call(CentralAiPolicy.Configuration config,AiCopilotProtocol.Prompt prompt);
}
