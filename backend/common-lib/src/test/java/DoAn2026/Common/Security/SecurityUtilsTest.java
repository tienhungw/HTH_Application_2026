package DoAn2026.Common.Security;

import DoAn2026.Common.Exception.AppException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityUtilsTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void currentUserId_fromHeaderPrincipal() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("0d6f3a52-8f0e-4c55-9a51-3c2b7f1e9d10", null, List.of()));

        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo("0d6f3a52-8f0e-4c55-9a51-3c2b7f1e9d10");
    }

    // Principal ẩn danh của Spring cũng là String: không được coi là userId
    @Test
    void anonymousPrincipal_isUnauthenticated() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken("key", "anonymousUser",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThatThrownBy(SecurityUtils::getCurrentUserId).isInstanceOf(AppException.class);
    }
}
