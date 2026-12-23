package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.LocalPrivacySerialGate;
import java.util.Map;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.handler.MappedInterceptor;
import static org.junit.jupiter.api.Assertions.*;

class LocalPrivacyModeTest {
    private static AnnotationConfigApplicationContext context(String value) {
        var ctx = new AnnotationConfigApplicationContext();
        if (value != null) ctx.getEnvironment().getPropertySources().addFirst(
            new MapPropertySource("fixture", Map.of("careeros.privacy.single-instance-erase", value)));
        ctx.register(LocalPrivacySerialGate.class, LocalPrivacyRetryConfig.class);
        ctx.refresh();
        return ctx;
    }
    @Test void missingAndFalseDoNotActivateSerializationOrRetryScheduling() {
        for (String value:new String[]{null,"false"}) {
            try(var ctx=context(value)) {
                assertTrue(ctx.getBeansOfType(LocalPrivacySerialGate.class).isEmpty());
                assertTrue(ctx.getBeansOfType(LocalPrivacyRetryConfig.class).isEmpty());
                assertFalse(!ctx.getBeansOfType(org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor.class).isEmpty());
            }
        }
    }
    private static final class TestRegistry extends InterceptorRegistry {
        List<Object> registered(){return getInterceptors();}
    }
    @Test void explicitTrueActivatesBothAndRequestsAcquireThenReleaseSameLock() throws Exception {
        try(var ctx=context("true")) {
            assertNotNull(ctx.getBean(LocalPrivacyRetryConfig.class));
            assertTrue(!ctx.getBeansOfType(org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor.class).isEmpty());
            var registry=new TestRegistry();
            ctx.getBean(LocalPrivacySerialGate.class).addInterceptors(registry);
            assertEquals(1,registry.registered().size());
            var interceptor=assertInstanceOf(MappedInterceptor.class, registry.registered().get(0)).getInterceptor();
            var request=new MockHttpServletRequest("GET","/api/auth/me");
            var response=new MockHttpServletResponse();
            assertFalse(LocalPrivacySerialGate.LOCK.isHeldByCurrentThread());
            assertTrue(interceptor.preHandle(request,response,this));
            try { assertTrue(LocalPrivacySerialGate.LOCK.isHeldByCurrentThread()); }
            finally { interceptor.afterCompletion(request,response,this,null); }
            assertFalse(LocalPrivacySerialGate.LOCK.isHeldByCurrentThread());
        }
    }
}
