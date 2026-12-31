package com.careeros.careeros_backend.config;

import java.time.*;
import java.util.List;

/** Fixed synthetic clock; no provider credentials or live calls. */
public final class HostedProviderAccessPolicyFixture {
    public static final Instant NOW=Instant.parse("2026-12-30T09:10:00Z");
    private HostedProviderAccessPolicyFixture(){}
    public static HostedValidationPolicy validation(String provider){return HostedValidationPolicyTest.p(provider);}
    public static HostedBetaPolicy enabled(String provider){
        var env=HostedFullInvitePolicyTest.valid(NOW);
        String prefix="careeros.full-provider."+provider+".";
        env.setProperty(prefix+"enabled","true");
        for(String flag:List.of("operator-ack","fixture-verified","free-plan-ack","terms-privacy-ack","exclusive-runtime-ack","ledger-handover-ack","consent-workflow-ack","public-source-rights-ack"))env.setProperty(prefix+flag,"true");
        env.setProperty(prefix+"starts-at",NOW.minusSeconds(15).toString());
        env.setProperty(prefix+"expires-at",NOW.plusSeconds(300).toString());
        if("jsearch".equals(provider))env.setProperty("JSEARCH_FREE_PLAN_CONFIRMED","true");
        return HostedBetaPolicy.from(env,Clock.fixed(NOW,ZoneOffset.UTC));
    }
}
