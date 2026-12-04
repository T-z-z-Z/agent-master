package com.chengming.med.common.auth;

import com.chengming.med.common.error.AppException;
import com.chengming.med.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthInterceptorTest {

    static class SecuredController {
        @RequirePermission("admin.user.manage")
        public void secured() {
        }

        public void open() {
        }
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private HandlerMethod handler(String method) throws NoSuchMethodException {
        return new HandlerMethod(new SecuredController(), SecuredController.class.getMethod(method));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        TokenAuthenticator authenticator = mock(TokenAuthenticator.class);
        AuthInterceptor interceptor = new AuthInterceptor(authenticator);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(new MockHttpServletRequest(), response, handler("secured"));

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void invalidTokenReturns401() throws Exception {
        TokenAuthenticator authenticator = mock(TokenAuthenticator.class);
        when(authenticator.authenticate("bad")).thenThrow(AppException.unauthorized("登录状态已失效"));
        AuthInterceptor interceptor = new AuthInterceptor(authenticator);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer bad");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(request, response, handler("secured"));

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void missingPermissionReturns403() throws Exception {
        TokenAuthenticator authenticator = mock(TokenAuthenticator.class);
        when(authenticator.authenticate("patient-token")).thenReturn(TestFixtures.patient());
        AuthInterceptor interceptor = new AuthInterceptor(authenticator);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer patient-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(request, response, handler("secured"));

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void permittedUserIsStoredAndCleared() throws Exception {
        TokenAuthenticator authenticator = mock(TokenAuthenticator.class);
        when(authenticator.authenticate("admin-token")).thenReturn(TestFixtures.admin());
        AuthInterceptor interceptor = new AuthInterceptor(authenticator);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer admin-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        HandlerMethod handler = handler("secured");

        boolean allowed = interceptor.preHandle(request, response, handler);

        assertThat(allowed).isTrue();
        assertThat(UserContext.get()).isNotNull();
        assertThat(UserContext.get().username()).isEqualTo("admin@demo");
        interceptor.afterCompletion(request, response, handler, null);
        assertThat(UserContext.get()).isNull();
    }

    @Test
    void handlerWithoutPermissionAnnotationOnlyRequiresLogin() throws Exception {
        TokenAuthenticator authenticator = mock(TokenAuthenticator.class);
        when(authenticator.authenticate("patient-token")).thenReturn(TestFixtures.patient());
        AuthInterceptor interceptor = new AuthInterceptor(authenticator);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "patient-token");

        boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), handler("open"));

        assertThat(allowed).isTrue();
    }
}
