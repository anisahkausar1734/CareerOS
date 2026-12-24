package com.careeros.careeros_backend.sessionvalidation;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import static org.junit.jupiter.api.Assertions.*;
class SessionValidationBuildGuardTest {
    @Test void validationArtifactRejectsOrdinaryAndHostedModeBeforeBeans(){
        assertThrows(IllegalStateException.class,()->SessionValidationBuildGuard.sessionValidationArtifactGuard(new MockEnvironment()).postProcessBeanFactory(new DefaultListableBeanFactory()));
        var hosted=new MockEnvironment().withProperty("careeros.hosted-pilot.enabled","true");hosted.setActiveProfiles("hosted-pilot");
        assertThrows(IllegalStateException.class,()->SessionValidationBuildGuard.sessionValidationArtifactGuard(hosted).postProcessBeanFactory(new DefaultListableBeanFactory()));
    }
}
