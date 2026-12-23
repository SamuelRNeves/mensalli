package dev.samuelneves.mensalli.importacao;

import dev.samuelneves.mensalli.aluno.AlunoService;
import dev.samuelneves.mensalli.aluno.DadosAluno;
import dev.samuelneves.mensalli.aluno.OrigemAluno;
import dev.samuelneves.mensalli.assinatura.AssinaturaService;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.common.NotFoundException;
import dev.samuelneves.mensalli.plano.Plano;
import dev.samuelneves.mensalli.plano.PlanoRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.text.Normalizer;
import java.util.*;

/**
 * Importa alunos de uma planilha. O navegador lê o arquivo (CSV ou Excel) e manda as linhas já
 * separadas; aqui cada linha é validada e gravada sozinha, então uma linha ruim não derruba as outras.
 */
@RestController
@RequestMapping("/api/alunos/importar")
public class ImportacaoController {

    static final int MAX_LINHAS = 1000;
    static final int DIA_PADRAO = 10;

    private final AlunoService alunoService;
    private final AssinaturaService assinaturaService;
    private final PlanoRepository planos;
    private final CurrentUser currentUser;

    public ImportacaoController(AlunoService alunoService, AssinaturaService assinaturaService,
                                PlanoRepository planos, CurrentUser currentUser) {
        this.alunoService = alunoService;
        this.assinaturaService = assinaturaService;
        this.planos = planos;
        this.currentUser = currentUser;
    }

    public record Linha(int linha, String nome, String cpf, String email, String telefone, String plano,
                        String diaVencimento) {
    }

    public record ImportacaoRequest(
            @NotNull @Size(min = 1, max = MAX_LINHAS, message = "Envie de 1 a " + MAX_LINHAS + " linhas por vez")
            List<Linha> linhas,
            boolean vincularPlanos
    ) {
    }

    /** Ocorrência de uma linha: erro (não importou), ignorada (já existia) ou aviso (importou com ressalva). */
    public record Ocorrencia(int linha, String nome, String motivo) {
    }

    public record ImportacaoResponse(int importados, int comPlano, List<Ocorrencia> erros, List<Ocorrencia> ignorados,
                                     List<Ocorrencia> avisos) {
    }

    @PostMapping
    public ImportacaoResponse importar(@Valid @RequestBody ImportacaoRequest req) {
        UUID tenantId = currentUser.tenantId();
        Map<String, Plano> planosPorNome = new HashMap<>();
        for (Plano p : planos.findByTenantIdOrderByNomeAsc(tenantId)) {
            if (p.isAtivo()) planosPorNome.put(chave(p.getNome()), p);
        }

        int importados = 0, comPlano = 0;
        List<Ocorrencia> erros = new ArrayList<>(), ignorados = new ArrayList<>(), avisos = new ArrayList<>();
        Set<String> cpfsNoArquivo = new HashSet<>();

        for (Linha l : req.linhas()) {
            String nome = l.nome() == null ? "" : l.nome().trim();
            DadosAluno dados;
            try {
                dados = DadosAluno.normalizar(l.nome(), l.cpf(), l.email(), l.telefone());
            } catch (BusinessException e) {
                erros.add(new Ocorrencia(l.linha(), nome, e.getMessage()));
                continue;
            }
            if (dados.cpf() != null && !cpfsNoArquivo.add(dados.cpf())) {
                ignorados.add(new Ocorrencia(l.linha(), dados.nome(), "CPF repetido na planilha"));
                continue;
            }
            var existente = alunoService.buscarDuplicado(tenantId, dados);
            if (existente.isPresent()) {
                ignorados.add(new Ocorrencia(l.linha(), dados.nome(), "Já cadastrado como " + existente.get().getNome()));
                continue;
            }

            var aluno = alunoService.criar(tenantId, dados, OrigemAluno.IMPORTACAO, false);
            importados++;

            boolean temPlano = l.plano() != null && !l.plano().isBlank();
            if (!req.vincularPlanos() || !temPlano) continue;
            Plano plano = planosPorNome.get(chave(l.plano()));
            if (plano == null) {
                avisos.add(new Ocorrencia(l.linha(), dados.nome(),
                        "Importado sem plano: não existe plano ativo chamado \"" + l.plano().trim() + "\""));
                continue;
            }
            int dia = lerDia(l.diaVencimento());
            if (dia == -1) {
                avisos.add(new Ocorrencia(l.linha(), dados.nome(),
                        "Dia de vencimento \"" + l.diaVencimento().trim() + "\" inválido; usei o dia " + DIA_PADRAO));
                dia = DIA_PADRAO;
            }
            try {
                assinaturaService.criar(tenantId, new AssinaturaService.Pedido(aluno.getId(), plano.getId(), dia, null, null));
                comPlano++;
            } catch (BusinessException | NotFoundException e) {
                avisos.add(new Ocorrencia(l.linha(), dados.nome(), "Importado sem plano: " + e.getMessage()));
            }
        }
        return new ImportacaoResponse(importados, comPlano, erros, ignorados, avisos);
    }

    /** "Musculação 3x" e "musculacao 3X " viram a mesma chave. */
    static String chave(String nome) {
        String semAcento = Normalizer.normalize(nome.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcento.replaceAll("\\s+", " ");
    }

    /** @return o dia (1 a 28), {@link #DIA_PADRAO} se vazio, ou -1 se inválido */
    static int lerDia(String valor) {
        if (valor == null || valor.isBlank()) return DIA_PADRAO;
        String d = valor.trim().replaceAll("(?i)^dia\\s*", "");
        // planilhas às vezes trazem "10.0" ou uma data completa (usa o dia)
        if (d.matches("\\d{1,2}(\\.0+)?")) d = d.replaceAll("\\.0+$", "");
        else if (d.matches("\\d{1,2}/\\d{1,2}(/\\d{2,4})?")) d = d.substring(0, d.indexOf('/'));
        else if (d.matches("\\d{4}-\\d{2}-\\d{2}.*")) d = d.substring(8, 10);
        try {
            int dia = Integer.parseInt(d);
            return dia >= 1 && dia <= 28 ? dia : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
