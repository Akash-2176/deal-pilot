package dev.akashmg.dealpilot.ai;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

    @Bean
    ExtractorRouter extractorRouter(@Value("${dealpilot.ai.enabled:true}") boolean enabled,
                                    @Value("${dealpilot.ai.model:claude-opus-5-5}") String model) {
        RuleBasedExtractor rules = new RuleBasedExtractor();
        String key = System.getenv("ANTHROPIC_API_KEY");
        if (enabled && key != null && !key.isBlank()) {
            log.info("DealPilot: using Claude ({}) for extraction, rules as fallback", model);
            return new ExtractorRouter(new ClaudeExtractor(AnthropicOkHttpClient.fromEnv(), model), rules);
        }
        log.info("DealPilot: no ANTHROPIC_API_KEY set, using the rule-based extractor");
        return new ExtractorRouter(null, rules);
    }
}
