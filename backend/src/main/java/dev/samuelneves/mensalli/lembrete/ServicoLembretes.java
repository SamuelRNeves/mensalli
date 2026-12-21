package dev.samuelneves.mensalli.lembrete;

import dev.samuelneves.mensalli.cobranca.Cobranca;
import dev.samuelneves.mensalli.cobranca.CobrancaRepository;
import dev.samuelneves.mensalli.cobranca.StatusCobranca;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import dev.samuelneves.mensalli.usuario.Usuario;
import dev.samuelneves.mensalli.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Régua de cobrança: todo dia envia o lembrete certo para cada cobrança em aberto,
 * e envia o recibo quando um pagamento é confirmado.
 */
@Service
public class ServicoLembretes {

    private static final Logger log = LoggerFactory.getLogger(ServicoLembretes.class);
    /** Maior antecedência e maior atraso que a tela permite configurar — limita a consulta diária. */
    private static final int MAX_DIAS_ANTES = 15;
    private static final int MAX_DIAS_ATRASO = 60 + CalendarioLembretes.TOLERANCIA_DIAS;

    private final CobrancaRepository cobrancas;
    private final TenantRepository tenants;
    private final UsuarioRepository usuarios;
    private final NotificacaoRepository notificacoes;
    private final EnvioEmail envio;
    private final TransactionTemplate tx;
    private final ZoneId zona;

    public ServicoLembretes(CobrancaRepository cobrancas, TenantRepository tenants, UsuarioRepository usuarios,
                            NotificacaoRepository notificacoes, EnvioEmail envio, TransactionTemplate tx,
                            MensalliProperties props) {
        this.cobrancas = cobrancas;
        this.tenants = tenants;
        this.usuarios = usuarios;
        this.notificacoes = notificacoes;
        this.envio = envio;
        this.tx = tx;
        this.zona = ZoneId.of(props.billing().zone());
    }

    public record Resultado(int enviados, int simulados, int falhas) {
    }

    @Scheduled(cron = "${mensalli.mail.cron}", zone = "${mensalli.billing.zone}")
    public void executarAgendado() {
        Resultado r = enviarLembretesDoDia();
        log.info("Régua de cobrança: {} enviados, {} simulados, {} falhas", r.enviados(), r.simulados(), r.falhas());
    }

    public Resultado enviarLembretesDoDia() {
        LocalDate hoje = LocalDate.now(zona);
        List<Cobranca> abertas = tx.execute(s ->
                cobrancas.emAbertoParaLembrete(hoje.minusDays(MAX_DIAS_ATRASO), hoje.plusDays(MAX_DIAS_ANTES)));

        Map<UUID, Tenant> cacheTenants = new HashMap<>();
        Map<UUID, String> cacheDonos = new HashMap<>();
        int enviados = 0, simulados = 0, falhas = 0;

        for (Cobranca c : abertas == null ? List.<Cobranca>of() : abertas) {
            Tenant t = cacheTenants.computeIfAbsent(c.getTenantId(), id -> tenants.findById(id).orElseThrow());
            Optional<EtapaLembrete> etapa = CalendarioLembretes.etapaDeHoje(c.getVencimento(), hoje, t.getRegua());
            if (etapa.isEmpty()) continue;
            String dono = cacheDonos.computeIfAbsent(t.getId(), this::emailDoDono);
            switch (enviar(t, c, etapa.get(), dono, hoje)) {
                case ENVIADO -> enviados++;
                case SIMULADO -> simulados++;
                case FALHOU -> falhas++;
                default -> { /* já enviado antes */ }
            }
        }
        return new Resultado(enviados, simulados, falhas);
    }

    /** Envia o recibo de uma cobrança recém-paga (via webhook do Asaas ou baixa manual). */
    public void enviarRecibo(UUID cobrancaId) {
        Cobranca c = tx.execute(s -> {
            Cobranca cob = cobrancas.findById(cobrancaId).orElse(null);
            if (cob != null) cob.getAluno().getEmail(); // carrega o aluno dentro da transação
            return cob;
        });
        if (c == null || c.getStatus() != StatusCobranca.PAGA || c.getAluno().getEmail() == null) return;
        Tenant t = tenants.findById(c.getTenantId()).orElseThrow();
        if (!t.getRegua().isAtiva() || !t.getRegua().isRecibo()) return;
        enviar(t, c, EtapaLembrete.RECIBO, emailDoDono(t.getId()), LocalDate.now(zona));
    }

    /**
     * Registra e envia. O registro vem primeiro: se outra execução já registrou esta etapa,
     * a constraint única impede o envio duplicado.
     */
    private Notificacao.Status enviar(Tenant t, Cobranca c, EtapaLembrete etapa, String dono, LocalDate hoje) {
        if (notificacoes.existsByCobrancaIdAndEtapaAndCanal(c.getId(), etapa, "EMAIL")) return Notificacao.Status.PENDENTE;
        String para = c.getAluno().getEmail();
        Notificacao n;
        try {
            n = tx.execute(s -> notificacoes.saveAndFlush(
                    new Notificacao(t.getId(), c.getId(), c.getAluno().getId(), etapa, para)));
        } catch (DataIntegrityViolationException e) {
            return Notificacao.Status.PENDENTE; // corrida com outra execução: ela envia
        }

        var msg = ModelosEmail.montar(etapa, new ModelosEmail.Dados(
                t.getNome(), c.getAluno().getNome(), c.getValor(), c.getVencimento(), c.getLinkPagamento(), hoje));
        Notificacao.Status status;
        String erro = null;
        try {
            status = envio.enviar(para, dono, t.getNome(), msg) == EnvioEmail.Resultado.ENVIADO
                    ? Notificacao.Status.ENVIADO : Notificacao.Status.SIMULADO;
        } catch (EnvioEmail.FalhaEnvioException e) {
            log.warn("Falha ao enviar {} da cobrança {}: {}", etapa, c.getId(), e.getMessage());
            status = Notificacao.Status.FALHOU;
            erro = e.getMessage();
        }
        UUID id = n.getId();
        Notificacao.Status fim = status;
        String erroFinal = erro;
        tx.executeWithoutResult(s -> notificacoes.findById(id).ifPresent(x -> x.concluir(fim, erroFinal)));
        return status;
    }

    private String emailDoDono(UUID tenantId) {
        return usuarios.findFirstByTenantIdOrderByCriadoEmAsc(tenantId).map(Usuario::getEmail).orElse(null);
    }
}
