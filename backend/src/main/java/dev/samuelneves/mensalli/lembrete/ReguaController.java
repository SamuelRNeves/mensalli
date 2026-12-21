package dev.samuelneves.mensalli.lembrete;

import dev.samuelneves.mensalli.aluno.AlunoRepository;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.tenant.ReguaCobranca;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import dev.samuelneves.mensalli.usuario.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Configuração da régua de cobrança, prévia dos e-mails, envio de teste e histórico. */
@RestController
@RequestMapping("/api/regua")
public class ReguaController {

    private final TenantRepository tenants;
    private final AlunoRepository alunos;
    private final UsuarioRepository usuarios;
    private final NotificacaoRepository notificacoes;
    private final EnvioEmail envio;
    private final CurrentUser currentUser;
    private final TransactionTemplate tx;
    private final ZoneId zona;

    public ReguaController(TenantRepository tenants, AlunoRepository alunos, UsuarioRepository usuarios,
                           NotificacaoRepository notificacoes, EnvioEmail envio, CurrentUser currentUser,
                           TransactionTemplate tx, MensalliProperties props) {
        this.tenants = tenants;
        this.alunos = alunos;
        this.usuarios = usuarios;
        this.notificacoes = notificacoes;
        this.envio = envio;
        this.currentUser = currentUser;
        this.tx = tx;
        this.zona = ZoneId.of(props.billing().zone());
    }

    public record ReguaRequest(
            @NotNull Boolean ativa,
            @NotNull @Min(0) @Max(15) Integer diasAntes,
            @NotNull Boolean noDia,
            @NotNull @Min(0) @Max(30) Integer atrasoDias1,
            @NotNull @Min(0) @Max(60) Integer atrasoDias2,
            @NotNull Boolean recibo
    ) {
    }

    public record ReguaResponse(boolean ativa, int diasAntes, boolean noDia, int atrasoDias1, int atrasoDias2,
                                boolean recibo, boolean envioReal, long alunosSemEmail) {
    }

    public record Previa(String assunto, String html) {
    }

    public record ResultadoTeste(String para, EnvioEmail.Resultado resultado) {
    }

    @GetMapping
    public ReguaResponse obter() {
        UUID tenantId = currentUser.tenantId();
        return toResponse(tenants.findById(tenantId).orElseThrow().getRegua(), tenantId);
    }

    @PutMapping
    public ReguaResponse salvar(@Valid @RequestBody ReguaRequest req) {
        if (req.atrasoDias2() > 0 && req.atrasoDias2() <= req.atrasoDias1()) {
            throw new BusinessException("O segundo aviso de atraso precisa vir depois do primeiro");
        }
        UUID tenantId = currentUser.tenantId();
        ReguaCobranca regua = new ReguaCobranca(req.ativa(), req.diasAntes(), req.noDia(),
                req.atrasoDias1(), req.atrasoDias2(), req.recibo());
        tx.executeWithoutResult(s -> tenants.findById(tenantId).orElseThrow().setRegua(regua));
        return toResponse(regua, tenantId);
    }

    /** Como o e-mail de uma etapa chega para o aluno, com dados de exemplo e o nome do negócio. */
    @GetMapping("/previa")
    public Previa previa(@RequestParam EtapaLembrete etapa) {
        Tenant t = tenants.findById(currentUser.tenantId()).orElseThrow();
        var msg = ModelosEmail.montar(etapa, exemplo(t, etapa));
        return new Previa(msg.assunto(), msg.html());
    }

    /** Envia a prévia para o e-mail do próprio usuário, para ele ver no celular como fica. */
    @PostMapping("/teste")
    public ResultadoTeste enviarTeste(@RequestParam EtapaLembrete etapa) {
        Tenant t = tenants.findById(currentUser.tenantId()).orElseThrow();
        String para = usuarios.findById(currentUser.userId()).orElseThrow().getEmail();
        var msg = ModelosEmail.montar(etapa, exemplo(t, etapa));
        try {
            var resultado = envio.enviar(para, para, t.getNome(),
                    new ModelosEmail.Mensagem("[Teste] " + msg.assunto(), msg.html(), msg.texto()));
            return new ResultadoTeste(para, resultado);
        } catch (EnvioEmail.FalhaEnvioException e) {
            throw new BusinessException("O servidor de e-mail recusou o envio: " + e.getMessage());
        }
    }

    @GetMapping("/historico")
    public List<HistoricoLembrete> historico() {
        return notificacoes.historico(currentUser.tenantId());
    }

    private ModelosEmail.Dados exemplo(Tenant t, EtapaLembrete etapa) {
        LocalDate hoje = LocalDate.now(zona);
        ReguaCobranca r = t.getRegua();
        LocalDate vencimento = switch (etapa) {
            case ANTES -> hoje.plusDays(Math.max(r.getDiasAntes(), 1));
            case NO_DIA, RECIBO -> hoje;
            case ATRASO_1 -> hoje.minusDays(Math.max(r.getAtrasoDias1(), 1));
            case ATRASO_2 -> hoje.minusDays(Math.max(r.getAtrasoDias2(), 1));
        };
        return new ModelosEmail.Dados(t.getNome(), "Carla Mendes", new BigDecimal("150.00"), vencimento,
                "https://www.asaas.com/i/exemplo", hoje);
    }

    private ReguaResponse toResponse(ReguaCobranca r, UUID tenantId) {
        return new ReguaResponse(r.isAtiva(), r.getDiasAntes(), r.isNoDia(), r.getAtrasoDias1(), r.getAtrasoDias2(),
                r.isRecibo(), envio.isEnvioReal(), alunos.countByTenantIdAndAtivoTrueAndEmailIsNull(tenantId));
    }
}
