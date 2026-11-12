package com.poolfund.user.security;

import com.poolfund.user.config.JwtAuthenticationFilter;
import com.poolfund.user.enums.Role;
import com.poolfund.user.model.User;
import com.poolfund.user.service.JwtService;
import com.poolfund.user.support.TestUsers;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

public class JwtAuthenticationFilterTest {
    private final JwtService jwtService =
            new JwtService("filter-test-secret-filter-test-secret-0123456789",3_600_000L);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();


    @AfterEach
    void clearSecurityContext(){
        SecurityContextHolder.clearContext();
    }

    @Test
    void noAuthorizationHeader_continuesUnauthenticated() throws Exception{
        filter.doFilter(request,response,chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void nonBearerScheme_isIgnored() throws ServletException, IOException {
        request.addHeader("Authorization", "Basic jnkcjbkwbcu");
        filter.doFilter(request,response,chain);


        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void validToken_populatesSecurityContext() throws ServletException, IOException {
        User user = TestUsers.withId();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(user));
        filter.doFilter(request,response,chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo(user.getId().toString());
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).contains("ROLE_MEMBER");
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void invalidBearerToken_leavesContextEmpty() throws ServletException, IOException {
        request.addHeader("Authorization", "Bearer not-a-jwt" );
        filter.doFilter(request,response,chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void emptyBearerToken_isTreatedAsInvalid_notAServerError() throws ServletException, IOException {
        request.addHeader("Authorization", "Bearer " );
        filter.doFilter(request,response,chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
