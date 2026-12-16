package DoAn2026.AuthService.Repository;

import DoAn2026.AuthService.Entity.AccountIdentity;
import DoAn2026.AuthService.Enums.SocialProvider;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountIdentityRepository extends JpaRepository<AccountIdentity, Long> {

    @EntityGraph(attributePaths = "account")
    Optional<AccountIdentity> findByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

    Optional<AccountIdentity> findByAccountIdAndProvider(String accountId, SocialProvider provider);

    long countByAccountId(String accountId);

    void deleteByAccountId(String accountId);
}
