package dev.samuelneves.mensalli.cobranca;

import dev.samuelneves.mensalli.aluno.Aluno;
import dev.samuelneves.mensalli.asaas.AsaasClient;
import dev.samuelneves.mensalli.asaas.AsaasClientFactory;
import dev.samuelneves.mensalli.asaas.AsaasDtos.CustomerRequest;
import dev.samuelneves.mensalli.asaas.AsaasDtos.PaymentRequest;
import dev.samuelneves.mensalli.asaas.AsaasDtos.PaymentResponse;
import dev.samuelneves.mensalli.asaas.AsaasException;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

/**
 * Envia cobranças já salvas no banco para o Asaas.
 *
 * A cobrança é SEMPRE gravada localmente antes (com constraint única por competência),
 * e só depois vai para o Asaas usando o id local como externalReference. Assim uma falha
 * no Asaas nunca impede o registro, e um reenvio não duplica nada.
 */
@Service
public class IntegracaoAsaasService {

    private static final Logger log = LoggerFactory.getLogger(IntegracaoAsaasService.class);
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");

    private final CobrancaRepository cobrancas;
    private final TenantRepository tenants;
    private final AsaasClientFactory asaasFactory;

    public IntegracaoAsaasService(CobrancaRepository cobrancas, TenantRepository tenants,
                                  AsaasClientFactory asaasFactory) {
        this.cobrancas = cobrancas;
        this.tenants = tenants;
        this.asaasFactory = asaasFactory;
    }

    /**
     * Tenta enviar a cobrança. Nunca lança exceção: em caso de erro, grava a mensagem
     * em {@code erroIntegracao} para o dono do negócio ver no painel.
     *
     * @return true se a cobrança ficou com link de pagamento
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean enviar(UUID cobrancaId) {
        Cobranca cobranca = cobrancas.findById(cobrancaId).orElseThrow();
        if (cobranca.getAsaasPaymentId() != null || !cobranca.isEmAberto()) return true;

        Tenant tenant = tenants.findById(cobranca.getTenantId()).orElseThrow();
        Optional<AsaasClient> cliente = asaasFactory.para(tenant);
        if (cliente.isEmpty()) return false; // modo manual: sem Asaas configurado

        try {
            String customerId = garantirClienteAsaas(cliente.get(), cobranca.getAluno());
            PaymentResponse resp = cliente.get().criarCobranca(new PaymentRequest(
                    customerId,
                    cobranca.getFormaPagamento().codigoAsaas(),
                    cobranca.getValor(),
                    cobranca.getVencimento(),
                    "Mensalidade " + tenant.getNome() + " - " + cobranca.getVencimento().format(MES),
                    cobranca.getId().toString()));
            cobranca.setAsaasPaymentId(resp.id());
            cobranca.setLinkPagamento(resp.invoiceUrl());
            cobranca.setErroIntegracao(null);
            return true;
        } catch (AsaasException e) {
            log.warn("Falha ao enviar cobrança {} ao Asaas: {}", cobrancaId, e.getMessage());
            cobranca.setErroIntegracao(e.getMessage());
            return false;
        }
    }

    private String garantirClienteAsaas(AsaasClient cliente, Aluno aluno) {
        if (aluno.getAsaasCustomerId() != null) return aluno.getAsaasCustomerId();
        if (aluno.getCpf() == null) {
            throw new AsaasException("O Asaas exige CPF/CNPJ do aluno para gerar a cobrança", 0);
        }
        String id = cliente.criarCliente(new CustomerRequest(
                aluno.getNome(), aluno.getCpf(), aluno.getEmail(), aluno.getTelefone(),
                aluno.getId().toString(),
                // as notificações ficam por conta do Mensalli (WhatsApp na fase 2)
                Boolean.TRUE)).id();
        aluno.setAsaasCustomerId(id);
        return id;
    }

    /** Remove a cobrança no Asaas (usado ao cancelar). Erros são registrados e repassados. */
    public void remover(Tenant tenant, String asaasPaymentId) {
        asaasFactory.para(tenant).ifPresent(c -> c.removerCobranca(asaasPaymentId));
    }
}
