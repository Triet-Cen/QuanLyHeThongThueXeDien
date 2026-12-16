package com.example.QuanLyChoThueXeDien.admin;

import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.config.AccountStatusInterceptor;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountStatusInterceptorTests {
    final AccountRepository accounts=mock(AccountRepository.class);
    final AccountStatusInterceptor interceptor=new AccountStatusInterceptor(accounts);

    @BeforeEach void login() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "hoang@gmail.com","x",AuthorityUtils.createAuthorityList("ROLE_CUSTOMER")));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void lockedUserIsLoggedOutAndRedirected() throws Exception {
        when(accounts.findStatusByEmail("hoang@gmail.com")).thenReturn(Optional.of("INACTIVE"));
        var request=new MockHttpServletRequest("GET","/profile");
        var session=(MockHttpSession) request.getSession();
        var response=new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(request,response,new Object()));
        assertTrue(session.isInvalid());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("/login?locked",response.getRedirectedUrl());
    }

    @Test void activeUserPasses() throws Exception {
        when(accounts.findStatusByEmail("hoang@gmail.com")).thenReturn(Optional.of("ACTIVE"));
        assertTrue(interceptor.preHandle(new MockHttpServletRequest(),new MockHttpServletResponse(),new Object()));
    }
}
