package dev.samuelneves.mensalli.tenant;

import dev.samuelneves.mensalli.asaas.AsaasClientFactory;
import dev.samuelneves.mensalli.asaas.AsaasException;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.CryptoService;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.config.MensalliProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Configurações do negócio: nome e integração com o Asaas. */
@RestController
@RequestMapping("/api/configuracao")
public class ConfiguracaoController {

    private final TenantRepository tenants;
    private final AsaasClientFactory asaasFactory;
    private final CryptoService crypto;
    private final CurrentUser currentUser;
    private final TransactionTemplate tx;
    private final MensalliProperties props;

    public ConfiguracaoController(TenantRepository tenants, AsaasClientFactory asaasFactory, CryptoService crypto,
                                  CurrentUser currentUser, TransactionTemplate tx, MensalliProperties props) {
        this.tenants = tenants;
        this.asaasFactory = asaasFactory;
        this.crypto = crypto;
        this.currentUser = currentUser;
        this.tx = tx;
        this.props = props;
    }

    public record ConfiguracaoResponse(String nomeNegocio, boolean asaasConfigurado, AsaasAmbiente asaasAmbiente,
                                       String webhookUrl, String webhookToken) {
    }

    public record NegocioRequest(@NotBlank @Size(max = 120) String nomeNegocio) {
    }

    public record AsaasRequest(@NotBlank(message = "Informe a chave de API") String apiKey,
                               @NotNull AsaasAmbiente ambiente) {
    }

    @GetMapping
    public ConfiguracaoResponse obter() {
        return toResponse(tenants.findById(currentUser.tenantId()).orElseThrow());
    }

    @PutMapping("/negocio")
    public ConfiguracaoResponse atualizarNegocio(@Valid @RequestBody NegocioRequest req) {
        UUID tenantId = currentUser.tenantId();
        return tx.execute(s -> {
            Tenant t = tenants.findById(tenantId).orElseThrow();
            t.setNome(req.nomeNegocio().trim());
            return toResponse(t);
        });
    }

    /** Valida a chave chamando o Asaas antes de salvar (criptografada). */
    @PutMapping("/asaas")
    public ConfiguracaoResponse configurarAsaas(@Valid @RequestBody AsaasRequest req) {
        String chave = req.apiKey().trim();
        try {
            asaasFactory.criar(chave, req.ambiente()).testarConexao();
        } catch (AsaasException e) {
            throw new BusinessException("Não consegui validar a chave no Asaas (" + req.ambiente()
                    + "). Confira a chave e o ambiente. Detalhe: " + e.getMessage());
        }
        UUID tenantId = currentUser.tenantId();
        return tx.execute(s -> {
            Tenant t = tenants.findById(tenantId).orElseThrow();
            t.setAsaasApiKeyEnc(crypto.encrypt(chave));
            t.setAsaasAmbiente(req.ambiente());
            return toResponse(t);
        });
    }

    @DeleteMapping("/asaas")
    public ConfiguracaoResponse removerAsaas() {
        UUID tenantId = currentUser.tenantId();
        return tx.execute(s -> {
            Tenant t = tenants.findById(tenantId).orElseThrow();
            t.setAsaasApiKeyEnc(null);
            return toResponse(t);
        });
    }

    private ConfiguracaoResponse toResponse(Tenant t) {
        String base = props.publicUrl().replaceAll("/+$", "");
        return new ConfiguracaoResponse(t.getNome(), t.isAsaasConfigurado(), t.getAsaasAmbiente(),
                base + "/api/webhooks/asaas/" + t.getId(), t.getWebhookToken());
    }
}
