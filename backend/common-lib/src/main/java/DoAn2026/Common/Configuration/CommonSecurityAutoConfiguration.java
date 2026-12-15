package DoAn2026.Common.Configuration;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Security.HeaderAuthenticationFilter;
import DoAn2026.Common.Security.InternalTokenFilter;
import DoAn2026.Common.Security.JsonErrorWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.LocaleResolver;

import java.util.ArrayList;
import java.util.List;

/**
 * Cấu hình bảo mật mặc định cho service phía sau Gateway: đọc header X-User-Id / X-User-Role do Gateway gắn,
 * kiểm tra X-Internal-Token cho /internal/**. Service nào cần khác thì tự khai báo SecurityFilterChain riêng.
 * Chạy trước SecurityAutoConfiguration để thay filter chain mặc định của Spring Boot.
 */
@AutoConfiguration(after = CommonWebAutoConfiguration.class, before = SecurityAutoConfiguration.class)
@ConditionalOnClass(name = "org.springframework.security.web.SecurityFilterChain")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(CommonSecurityAutoConfiguration.AppSecurityProperties.class)
public class CommonSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JsonErrorWriter jsonErrorWriter(ObjectMapper objectMapper, MessageSource messageSource,
                                           LocaleResolver localeResolver) {
        return new JsonErrorWriter(objectMapper, messageSource, localeResolver);
    }

    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   AppSecurityProperties properties,
                                                   JsonErrorWriter errorWriter,
                                                   @Value("${app.internal-token:}") String internalToken) throws Exception {
        // Filter tạo bằng new (không đăng ký làm bean) để Spring Boot không gắn thêm lần nữa vào servlet container
        InternalTokenFilter internalTokenFilter = new InternalTokenFilter(internalToken, errorWriter);
        HeaderAuthenticationFilter headerAuthenticationFilter = new HeaderAuthenticationFilter();

        String[] publicPaths = properties.getPublicPaths().toArray(String[]::new);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/actuator/health/**", "/v3/api-docs/**", "/swagger-ui/**",
                            "/swagger-ui.html", "/error").permitAll();
                    if (publicPaths.length > 0) {
                        auth.requestMatchers(publicPaths).permitAll();
                    }
                    // /internal/** đã được InternalTokenFilter kiểm tra
                    auth.requestMatchers(ApiConstants.INTERNAL_BASE + "/**").permitAll();
                    auth.requestMatchers(ApiConstants.ADMIN_BASE + "/**").hasRole(ApiConstants.ROLE_ADMIN);
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint((req, res, ex) ->
                                errorWriter.write(req, res, CommonErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((req, res, ex) ->
                                errorWriter.write(req, res, CommonErrorCode.FORBIDDEN)))
                .addFilterBefore(internalTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(headerAuthenticationFilter, InternalTokenFilter.class);
        return http.build();
    }

    /**
     * app.security.public-paths: danh sách đường dẫn (Ant pattern) không cần đăng nhập của từng service.
     */
    @Getter
    @Setter
    @ConfigurationProperties(prefix = "app.security")
    public static class AppSecurityProperties {

        private List<String> publicPaths = new ArrayList<>();
    }
}
