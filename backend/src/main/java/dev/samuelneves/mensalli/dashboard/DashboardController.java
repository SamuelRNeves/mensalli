package dev.samuelneves.mensalli.dashboard;

import dev.samuelneves.mensalli.aluno.AlunoRepository;
import dev.samuelneves.mensalli.cobranca.CobrancaRepository;
import dev.samuelneves.mensalli.cobranca.Inadimplente;
import dev.samuelneves.mensalli.cobranca.StatusCobranca;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.config.MensalliProperties;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final CobrancaRepository cobrancas;
    private final AlunoRepository alunos;
    private final CurrentUser currentUser;
    private final ZoneId zona;

    public DashboardController(CobrancaRepository cobrancas, AlunoRepository alunos,
                               CurrentUser currentUser, MensalliProperties props) {
        this.cobrancas = cobrancas;
        this.alunos = alunos;
        this.currentUser = currentUser;
        this.zona = ZoneId.of(props.billing().zone());
    }

    public record DashboardResponse(String competencia, BigDecimal recebidoNoMes, BigDecimal aReceberNoMes,
                                    BigDecimal totalVencido, long alunosAtivos, List<Inadimplente> inadimplentes) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public DashboardResponse resumo() {
        UUID tenantId = currentUser.tenantId();
        YearMonth mes = YearMonth.now(zona);
        OffsetDateTime inicioMes = mes.atDay(1).atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime inicioProximo = mes.plusMonths(1).atDay(1).atStartOfDay(zona).toOffsetDateTime();

        return new DashboardResponse(
                mes.toString(),
                cobrancas.totalRecebido(tenantId, inicioMes, inicioProximo),
                cobrancas.totalPorStatusEVencimento(tenantId, StatusCobranca.PENDENTE, mes.atDay(1), mes.atEndOfMonth()),
                cobrancas.totalVencido(tenantId),
                alunos.countByTenantIdAndAtivoTrue(tenantId),
                cobrancas.inadimplentes(tenantId));
    }
}
