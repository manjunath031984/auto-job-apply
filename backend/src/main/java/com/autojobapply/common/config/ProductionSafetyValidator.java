package com.autojobapply.common.config;

import com.autojobapply.common.config.AppProperties.OpenAi;
import com.autojobapply.common.config.AppProperties.Supabase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

import java.util.Arrays;

@Configuration
public class ProductionSafetyValidator {

    private static final Logger log = LoggerFactory.getLogger(ProductionSafetyValidator.class);

    private final Environment environment;
    private final AppProperties appProperties;

    public ProductionSafetyValidator(Environment environment, AppProperties appProperties) {
        this.environment = environment;
        this.appProperties = appProperties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void validate() {
        if (!Arrays.asList(environment.getActiveProfiles()).contains("prod")) {
            return;
        }
        Supabase supabase = appProperties.getSupabase();
        if (blank(supabase.getJwtSecret())) {
            throw new IllegalStateException("Production requires SUPABASE_JWT_SECRET");
        }
        if (blank(supabase.getUrl()) || blank(supabase.getServiceRoleKey())) {
            throw new IllegalStateException("Production requires SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY for storage");
        }
        OpenAi openAi = appProperties.getOpenAi();
        if (openAi.isEnabled() && blank(openAi.getApiKey())) {
            throw new IllegalStateException("Production requires OPENAI_API_KEY when app.openai.enabled=true");
        }
        log.info("Production safety checks passed (secrets present; values not logged)");
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
