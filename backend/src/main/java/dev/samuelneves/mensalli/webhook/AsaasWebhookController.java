package dev.samuelneves.mensalli.webhook;

import dev.samuelneves.mensalli.asaas.AsaasDtos.WebhookPayload;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;
import java.util.UUID;

/**
 * Endpoint público que recebe os webhooks do Asaas. Cada negócio tem sua URL
 * (/api/webhooks/asaas/{tenantId}) e seu token, que o Asaas envia no header asaas-access-token.
 */
@RestController
@RequestMapping("/api/webhooks/asaas")
public class AsaasWebhookController {

    private final TenantRepository tenants;
    private final AsaasWebhookService service;

    public AsaasWebhookController(TenantRepository tenants, AsaasWebhookService service) {
        this.tenants = tenants;
        this.service = service;
    }

    @PostMapping("/{tenantId}")
    public ResponseEntity<Void> receber(@PathVariable UUID tenantId,
                                        @RequestHeader(name = "asaas-access-token", required = false) String token,
                                        @RequestBody WebhookPayload payload) {
        Optional<Tenant> tenant = tenants.findById(tenantId);
        if (tenant.isEmpty() || !tokenValido(tenant.get().getWebhookToken(), token)) {
            return ResponseEntity.status(401).build();
        }
        service.processar(tenantId, payload);
        return ResponseEntity.ok().build();
    }

    /** Comparação em tempo constante para não vazar o token por timing. */
    private static boolean tokenValido(String esperado, String recebido) {
        if (recebido == null) return false;
        return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8),
                recebido.getBytes(StandardCharsets.UTF_8));
    }
}
