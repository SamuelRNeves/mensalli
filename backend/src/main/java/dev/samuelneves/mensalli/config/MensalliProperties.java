package dev.samuelneves.mensalli.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "mensalli")
public record MensalliProperties(
        String jwtSecret,
        int jwtExpirationHours,
        String cryptoKey,
        String publicUrl,
        List<String> corsOrigins,
        Billing billing,
        Asaas asaas
) {
    public record Billing(int diasAntecedencia, String cron, String zone) {
    }

    public record Asaas(String sandboxUrl, String productionUrl) {
    }
}
