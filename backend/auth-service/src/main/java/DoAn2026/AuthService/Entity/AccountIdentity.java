package DoAn2026.AuthService.Entity;

import DoAn2026.AuthService.Enums.SocialProvider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Tài khoản Google / Facebook đã liên kết với một tài khoản của hệ thống. Một tài khoản có tối đa một liên kết mỗi
 * nhà cung cấp; một tài khoản Google/Facebook chỉ liên kết được với một tài khoản (unique trong V3__social_login.sql).
 */
@Entity
@Table(name = "account_identities")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountIdentity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 20)
    private SocialProvider provider;

    // Google: sub của ID token; Facebook: id người dùng theo app
    @Column(name = "provider_user_id", nullable = false, length = 255)
    private String providerUserId;

    // Email nhà cung cấp trả lúc liên kết (tham khảo, có thể khác email tài khoản)
    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "linked_at", nullable = false)
    private LocalDateTime linkedAt;
}
