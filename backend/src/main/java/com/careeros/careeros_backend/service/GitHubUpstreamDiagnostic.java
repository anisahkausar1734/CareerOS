package com.careeros.careeros_backend.service;

import org.springframework.http.HttpHeaders;
import java.util.logging.Logger;

/** Fixed fields only. Never log headers wholesale, error bodies, URI, token,
 * account, repository, IP, request metadata or exception text. */
final class GitHubUpstreamDiagnostic {
    private static final Logger LOG=Logger.getLogger(GitHubUpstreamDiagnostic.class.getName());
    private static String numeric(HttpHeaders headers,String name,long max){
        var values=headers.get(name);if(values==null||values.size()!=1)return "unknown";
        String v=values.get(0);if(v==null||!v.matches("[0-9]{1,12}"))return "unknown";
        try{long n=Long.parseLong(v);return n<=max?Long.toString(n):"unknown";}catch(NumberFormatException e){return "unknown";}
    }
    static String message(String stage,int status,HttpHeaders headers){
        String safeStage=switch(stage){case "API","ARCHIVE_API","ARCHIVE_DOWNLOAD"->stage;default->"OTHER";};
        String remaining=numeric(headers,"X-RateLimit-Remaining",1000000);
        String reset=numeric(headers,"X-RateLimit-Reset",99999999999L),retry=numeric(headers,"Retry-After",86400);
        String category=status==401?"AUTH_REJECTED":status==403||status==429?("0".equals(remaining)?"PRIMARY_LIMIT_REPORTED":"RESTRICTED_OR_SECONDARY"):"HTTP_FAILURE";
        return "GitHub upstream failure: stage="+safeStage+" status="+status+" category="+category+" remaining="+remaining+" resetEpoch="+reset+" retrySeconds="+retry;
    }
    static void record(String stage,int status,HttpHeaders headers){if(status>=400&&status<=599)LOG.info(message(stage,status,headers));}
}
