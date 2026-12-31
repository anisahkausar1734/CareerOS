package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.config.HostedFullInvitePolicyTest;
import com.careeros.careeros_backend.config.HostedBetaPolicyTest;
import com.careeros.careeros_backend.model.User;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
class CentralAiFullInviteConsentTest {
 @Test void actualFullPrivacyConsentBeforeHistoryAndNoDefaultDispatch(){Instant now=Instant.now();var p=new CentralAiPolicy(HostedFullInvitePolicyTest.valid(now));var u=User.builder().email(HostedBetaPolicyTest.EMAIL).id("fictional-owner").role("STUDENT").isActive(true).isEmailVerified(true).deletionPending(false).ownershipSchema(1).betaPrivacyVersion("full-v1").betaConsentAt(now.minusSeconds(1)).betaAdultAcceptedAt(now.minusSeconds(1)).build();assertTrue(p.fullInviteOwner(u));assertFalse(p.fullGroqFor(u.getEmail()));u.setBetaPrivacyVersion("beta-v1");assertFalse(p.fullInviteOwner(u));u.setBetaPrivacyVersion("full-v1");u.setIsEmailVerified(false);assertFalse(p.fullInviteOwner(u));u.setIsEmailVerified(true);u.setDeletionPending(true);assertFalse(p.fullInviteOwner(u));}
}
