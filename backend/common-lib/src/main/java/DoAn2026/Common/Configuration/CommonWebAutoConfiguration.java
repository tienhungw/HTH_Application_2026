package DoAn2026.Common.Configuration;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Exception.GlobalExceptionHandler;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springdoc.core.customizers.ParameterCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Nạp phần web dùng chung cho service Spring MVC: i18n, Jackson, correlation id, xử lý lỗi, Swagger.
 * Gắn điều kiện SERVLET để api-gateway (WebFlux) không bị nạp các bean này.
 * Chạy trước WebMvc/MessageSource auto-config để localeResolver và messageSource của ta được dùng.
 */
@AutoConfiguration(before = {WebMvcAutoConfiguration.class, MessageSourceAutoConfiguration.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CommonWebAutoConfiguration {

    public static final Locale VIETNAMESE = Locale.forLanguageTag("vi");

    // Đa ngôn ngữ theo header Accept-Language: hỗ trợ vi và en, mặc định vi
    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(List.of(VIETNAMESE, Locale.ENGLISH));
        resolver.setDefaultLocale(VIETNAMESE);
        return resolver;
    }

    // Message chung ở i18n/common-messages (common-lib), message riêng ở i18n/messages (từng service)
    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        // Service đặt trước để có thể ghi đè message chung
        source.setBasenames("i18n/messages", "i18n/common-messages");
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        source.setUseCodeAsDefaultMessage(true);
        source.setFallbackToSystemLocale(false);
        source.setDefaultLocale(VIETNAMESE);
        return source;
    }

    @Bean
    @ConditionalOnMissingBean
    public MessageTranslator messageTranslator(MessageSource messageSource) {
        return new MessageTranslator(messageSource);
    }

    // LocalDateTime (giờ Việt Nam, kèm +07:00) / LocalDate ghi dạng chuỗi ISO-8601, bỏ qua trường lạ trong JSON gửi lên
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer commonJacksonCustomizer() {
        return builder -> builder
                .modulesToInstall(new JavaTimeModule(), new VietnamTimeModule())
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS,
                        DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> registration = new FilterRegistrationBean<>(new CorrelationIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    // ID chuỗi ở đường dẫn / query / header: chuẩn hóa chữ thường trước khi vào controller (xem IdBindingAdvice)
    @Bean
    public IdBindingAdvice idBindingAdvice() {
        return new IdBindingAdvice();
    }

    // GlobalExceptionHandler tham chiếu class của Spring Security và Spring ORM nên chỉ nạp khi có đủ
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = {
            "org.springframework.security.access.AccessDeniedException",
            "org.springframework.orm.ObjectOptimisticLockingFailureException"})
    static class ExceptionHandlerConfiguration {

        @Bean
        @ConditionalOnMissingBean
        public GlobalExceptionHandler globalExceptionHandler(MessageSource messageSource) {
            return new GlobalExceptionHandler(messageSource);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "io.swagger.v3.oas.models.OpenAPI")
    static class OpenApiConfiguration {

        private static final String BEARER_SCHEME = "bearerAuth";

        @Bean
        @ConditionalOnMissingBean(OpenAPI.class)
        public OpenAPI openAPI(@Value("${spring.application.name:service}") String applicationName) {
            return new OpenAPI()
                    .info(new Info().title(applicationName).version("v1"))
                    .components(new Components().addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("JWT")))
                    .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
        }
    }

    /**
     * Tham số @ValidId (String) hiện trong Swagger là string/uuid như trước khi ID là String.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springdoc.core.customizers.ParameterCustomizer")
    static class IdParameterDocConfiguration {

        @Bean
        public ParameterCustomizer validIdParameterCustomizer() {
            return (parameter, methodParameter) -> {
                if (parameter != null && parameter.getSchema() != null
                        && methodParameter.hasParameterAnnotation(ValidId.class)) {
                    parameter.getSchema().setFormat("uuid");
                }
                return parameter;
            };
        }
    }

    /**
     * Đưa X-Correlation-Id (do Gateway sinh) vào MDC để log và event cùng một mã truy vết.
     */
    public static class CorrelationIdFilter extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(HttpServletRequest request,
                                        HttpServletResponse response,
                                        FilterChain chain) throws ServletException, IOException {
            String cid = request.getHeader(ApiConstants.HEADER_CORRELATION_ID);
            if (cid == null || cid.isBlank()) {
                cid = Ids.newId();
            }
            try {
                MDC.put(ApiConstants.MDC_CORRELATION_ID, cid);
                response.setHeader(ApiConstants.HEADER_CORRELATION_ID, cid);
                chain.doFilter(request, response);
            } finally {
                MDC.remove(ApiConstants.MDC_CORRELATION_ID);
            }
        }
    }
}
