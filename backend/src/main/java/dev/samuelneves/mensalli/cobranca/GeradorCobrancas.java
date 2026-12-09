package dev.samuelneves.mensalli.cobranca;

import dev.samuelneves.mensalli.assinatura.Assinatura;
import dev.samuelneves.mensalli.assinatura.AssinaturaRepository;
import dev.samuelneves.mensalli.config.MensalliProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Agendador diário: marca vencidas, gera as cobranças que vencem nos próximos dias
 * e reenvia ao Asaas as que ficaram sem link. Idempotente — pode rodar várias vezes.
 */
@Component
public class GeradorCobrancas {

    private static final Logger log = LoggerFactory.getLogger(GeradorCobrancas.class);

    private final AssinaturaRepository assinaturas;
    private final CobrancaRepository cobrancas;
    private final IntegracaoAsaasService integracao;
    private final TransactionTemplate tx;
    private final MensalliProperties props;

    public GeradorCobrancas(AssinaturaRepository assinaturas, CobrancaRepository cobrancas,
                            IntegracaoAsaasService integracao, TransactionTemplate tx,
                            MensalliProperties props) {
        this.assinaturas = assinaturas;
        this.cobrancas = cobrancas;
        this.integracao = integracao;
        this.tx = tx;
        this.props = props;
    }

    public record Resultado(int geradas, int enviadasAsaas, int vencidasMarcadas) {
    }

    @Scheduled(cron = "${mensalli.billing.cron}", zone = "${mensalli.billing.zone}")
    public void executarAgendado() {
        Resultado r = executar(null);
        log.info("Rotina de cobranças: {} geradas, {} enviadas ao Asaas, {} marcadas como vencidas",
                r.geradas(), r.enviadasAsaas(), r.vencidasMarcadas());
    }

    /** @param tenantId se informado, processa só este negócio (botão "gerar agora" no painel). */
    public Resultado executar(UUID tenantId) {
        LocalDate hoje = LocalDate.now(ZoneId.of(props.billing().zone()));

        Integer vencidas = tx.execute(s -> cobrancas.marcarVencidas(hoje, OffsetDateTime.now()));

        List<Assinatura> ativas = tx.execute(s -> tenantId == null
                ? assinaturas.ativasDeTodosOsTenants()
                : assinaturas.ativasDoTenant(tenantId));

        List<UUID> novas = new ArrayList<>();
        for (Assinatura a : ativas) {
            novas.addAll(gerarPara(a, hoje));
        }

        int enviadas = 0;
        for (UUID id : novas) {
            if (integracao.enviar(id)) enviadas++;
        }
        if (tenantId != null) {
            for (UUID id : cobrancas.semIntegracao(tenantId)) {
                if (integracao.enviar(id)) enviadas++;
            }
        }
        return new Resultado(novas.size(), enviadas, vencidas == null ? 0 : vencidas);
    }

    /** Gera (só no banco) as cobranças da assinatura que vencem dentro da janela. */
    public List<UUID> gerarPara(Assinatura a, LocalDate hoje) {
        List<UUID> criadas = new ArrayList<>();
        var vencimentos = CalendarioCobranca.vencimentosNaJanela(hoje, props.billing().diasAntecedencia(),
                a.getInicio(), a.getDiaVencimento(), a.getPlano().getPeriodicidadeMeses());

        for (var v : vencimentos) {
            if (cobrancas.existsByAssinaturaIdAndCompetencia(a.getId(), v.competenciaTexto())) continue;
            try {
                UUID id = tx.execute(s -> {
                    Cobranca c = new Cobranca();
                    c.setTenantId(a.getTenantId());
                    c.setAssinatura(a);
                    c.setAluno(a.getAluno());
                    c.setValor(a.getPlano().getValor());
                    c.setVencimento(v.data());
                    c.setCompetencia(v.competenciaTexto());
                    c.setFormaPagamento(a.getFormaPagamento());
                    return cobrancas.saveAndFlush(c).getId();
                });
                criadas.add(id);
            } catch (DataIntegrityViolationException e) {
                // outra execução criou a mesma competência ao mesmo tempo — tudo certo
                log.debug("Cobrança {} da assinatura {} já existia", v.competenciaTexto(), a.getId());
            }
        }
        return criadas;
    }
}
