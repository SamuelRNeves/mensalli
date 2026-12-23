package dev.samuelneves.mensalli.matricula;

import dev.samuelneves.mensalli.aluno.AlunoService;
import dev.samuelneves.mensalli.aluno.DadosAluno;
import dev.samuelneves.mensalli.aluno.OrigemAluno;
import dev.samuelneves.mensalli.assinatura.AssinaturaService;
import dev.samuelneves.mensalli.cobranca.CalendarioCobranca;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.FormaPagamento;
import dev.samuelneves.mensalli.common.NotFoundException;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.plano.Plano;
import dev.samuelneves.mensalli.plano.PlanoRepository;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Matrícula pelo link público: o aluno escolhe o plano, preenche os dados e já sai com a
 * primeira cobrança. Sem login — por isso valida tudo e limita tentativas por IP.
 */
@RestController
@RequestMapping("/api/publico/matricula")
public class MatriculaPublicaController {

    /** Dias de vencimento que o aluno pode escolher no formulário. */
    static final Set<Integer> DIAS_PERMITIDOS = Set.of(5, 10, 15, 20, 25);

    private final TenantRepository tenants;
    private final PlanoRepository planos;
    private final AlunoService alunoService;
    private final AssinaturaService assinaturaService;
    private final LimiteTentativas limite;
    private final ZoneId zona;

    public MatriculaPublicaController(TenantRepository tenants, PlanoRepository planos, AlunoService alunoService,
                                      AssinaturaService assinaturaService, LimiteTentativas limite,
                                      MensalliProperties props) {
        this.tenants = tenants;
        this.planos = planos;
        this.alunoService = alunoService;
        this.assinaturaService = assinaturaService;
        this.limite = limite;
        this.zona = ZoneId.of(props.billing().zone());
    }

    public record PlanoPublico(UUID id, String nome, BigDecimal valor, int periodicidadeMeses) {
    }

    public record PaginaMatricula(String negocio, List<PlanoPublico> planos, List<Integer> diasVencimento) {
    }

    public record MatriculaRequest(
            @NotBlank(message = "Informe seu nome completo") String nome,
            @NotBlank(message = "Informe seu CPF") String cpf,
            @NotBlank(message = "Informe seu e-mail") String email,
            @NotBlank(message = "Informe seu WhatsApp") String telefone,
            @NotNull(message = "Escolha um plano") UUID planoId,
            @NotNull(message = "Escolha o dia de vencimento") Integer diaVencimento,
            FormaPagamento formaPagamento,
            @NotNull Boolean aceite,
            /** Campo invisível: pessoas deixam vazio, robôs preenchem. */
            String site
    ) {
    }

    public record PrimeiraCobranca(LocalDate vencimento, BigDecimal valor, String linkPagamento) {
    }

    public record MatriculaResponse(String negocio, String aluno, String plano, BigDecimal valor,
                                    LocalDate primeiroVencimento, PrimeiraCobranca primeiraCobranca) {
    }

    @GetMapping("/{slug}")
    public PaginaMatricula pagina(@PathVariable String slug) {
        Tenant t = tenantAtivo(slug);
        List<PlanoPublico> ativos = planos.findByTenantIdOrderByNomeAsc(t.getId()).stream()
                .filter(Plano::isAtivo)
                .map(p -> new PlanoPublico(p.getId(), p.getNome(), p.getValor(), p.getPeriodicidadeMeses()))
                .toList();
        return new PaginaMatricula(t.getNome(), ativos, DIAS_PERMITIDOS.stream().sorted().toList());
    }

    @PostMapping("/{slug}")
    @ResponseStatus(HttpStatus.CREATED)
    public MatriculaResponse matricular(@PathVariable String slug, @Valid @RequestBody MatriculaRequest req,
                                        HttpServletRequest http) {
        if (!limite.permitir(http.getRemoteAddr() + "|" + slug)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Muitas tentativas seguidas. Aguarde alguns minutos e tente de novo.");
        }
        Tenant t = tenantAtivo(slug);
        if (req.site() != null && !req.site().isBlank()) {
            // campo invisível preenchido: é robô, não grava nada
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não foi possível concluir a matrícula");
        }
        if (!Boolean.TRUE.equals(req.aceite())) {
            throw new BusinessException("Para continuar, autorize o uso dos seus dados para a cobrança das mensalidades");
        }
        if (!DIAS_PERMITIDOS.contains(req.diaVencimento())) {
            throw new BusinessException("Escolha um dos dias de vencimento disponíveis");
        }
        Plano plano = planos.findByIdAndTenantId(req.planoId(), t.getId())
                .filter(Plano::isAtivo)
                .orElseThrow(() -> new BusinessException("Este plano não está mais disponível"));

        DadosAluno dados = DadosAluno.normalizar(req.nome(), req.cpf(), req.email(), req.telefone());
        if (dados.cpf() == null || dados.cpf().length() != 11) throw new BusinessException("Informe um CPF válido");
        alunoService.buscarDuplicado(t.getId(), dados).ifPresent(a -> {
            throw new BusinessException("Você já tem cadastro em " + t.getNome()
                    + ". Para mudar de plano, fale direto com o responsável.");
        });

        var aluno = alunoService.criar(t.getId(), dados, OrigemAluno.LINK, true);
        LocalDate hoje = LocalDate.now(zona);
        var resultado = assinaturaService.criarEGerarCobranca(t.getId(), new AssinaturaService.Pedido(
                aluno.getId(), plano.getId(), req.diaVencimento(), req.formaPagamento(), hoje));

        LocalDate primeiroVencimento = CalendarioCobranca.primeiraCompetencia(hoje, req.diaVencimento())
                .atDay(req.diaVencimento());
        PrimeiraCobranca primeira = resultado.primeiraCobranca()
                .map(c -> new PrimeiraCobranca(c.getVencimento(), c.getValor(), c.getLinkPagamento()))
                .orElse(null);
        return new MatriculaResponse(t.getNome(), aluno.getNome(), plano.getNome(), plano.getValor(),
                primeiroVencimento, primeira);
    }

    private Tenant tenantAtivo(String slug) {
        return tenants.findByMatriculaSlug(slug)
                .filter(Tenant::isMatriculaAtiva)
                .orElseThrow(() -> new NotFoundException("Este link de matrícula não está ativo"));
    }
}
