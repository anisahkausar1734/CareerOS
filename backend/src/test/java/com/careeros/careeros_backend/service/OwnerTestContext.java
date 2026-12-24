package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Synthetic service fixtures only. Runtime callers use AuthSessionGuard. */
final class OwnerTestContext {
    static void bind(User user){
        var request=new MockHttpServletRequest();
        OwnerScope.bind(request,user);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
    static void clear(){RequestContextHolder.resetRequestAttributes();}
}
