package dev.samuelneves.mensalli.assinatura;

import dev.samuelneves.mensalli.aluno.Aluno;
import dev.samuelneves.mensalli.aluno.AlunoRepository;
import dev.samuelneves.mensalli.cobranca.Cobranca;
import dev.samuelneves.mensalli.cobranca.CobrancaRepository;
import dev.samuelneves.mensalli.cobranca.GeradorCobrancas;
import dev.samuelneves.mensalli.cobranca.IntegracaoAsaasService;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.FormaPagamento;
import dev.samuelneves.mensalli.common.NotFoundException;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.plano.Plano;
import dev.samuelneves.mensalli.plano.PlanoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Vincula alunos a planos. Usado pela tela de alunos, pelo link de matrícula e pela importação.
 *
 * Sem @Transactional nos métodos de propósito: a assinatura é gravada (commit) antes de gerar a
 * cobrança, e a cobrança é gravada antes de ir ao Asaas — uma falha externa nunca desfaz o cadastro.
 */
@Service
public class AssinaturaService {

    private final AssinaturaRepository assinaturas;
    private final AlunoRepository alunos;
    private final PlanoRepository planos;
    private final CobrancaRepository cobrancas;
    private final GeradorCobrancas gerador;
    private final IntegracaoAsaasService integracao;
    private final TransactionTemplate tx;
    private final ZoneId zona;

    public AssinaturaService(AssinaturaRepository assinaturas, AlunoRepository alunos, PlanoRepository planos,
                             CobrancaRepository cobrancas, GeradorCobrancas gerador, IntegracaoAsaasService integracao,
                             TransactionTemplate tx, MensalliProperties props) {
        this.assinaturas = assinaturas;
        this.alunos = alunos;
        this.planos = planos;
        this.cobrancas = cobrancas;
        this.gerador = gerador;
        this.integracao = integracao;
        this.tx = tx;
        this.zona = ZoneId.of(props.billing().zone());
    }

    public record Pedido(UUID alunoId, UUID planoId, int diaVencimento, FormaPagamento formaPagamento,
                         LocalDate inicio) {
    }

    /** Só grava a assinatura. As cobranças saem na rotina diária (usado na importação em lote). */
    public UUID criar(UUID tenantId, Pedido p) {
        if (p.diaVencimento() < 1 || p.diaVencimento() > 28) {
            throw new BusinessException("Dia de vencimento deve ser entre 1 e 28");
        }
        return tx.execute(s -> {
            Aluno aluno = alunos.findByIdAndTenantId(p.alunoId(), tenantId)
                    .orElseThrow(() -> new NotFoundException("Aluno não encontrado"));
            Plano plano = planos.findByIdAndTenantId(p.planoId(), tenantId)
                    .orElseThrow(() -> new NotFoundException("Plano não encontrado"));
            if (!aluno.isAtivo()) throw new BusinessException("Aluno está desativado");
            if (!plano.isAtivo()) throw new BusinessException("Plano está desativado");
            if (assinaturas.existsByAlunoIdAndStatus(aluno.getId(), StatusAssinatura.ATIVA)) {
                throw new BusinessException("Este aluno já tem uma assinatura ativa");
            }
            Assinatura a = new Assinatura();
            a.setTenantId(tenantId);
            a.setAluno(aluno);
            a.setPlano(plano);
            a.setDiaVencimento(p.diaVencimento());
            a.setFormaPagamento(p.formaPagamento() == null ? FormaPagamento.INDEFINIDA : p.formaPagamento());
            a.setInicio(p.inicio() == null ? LocalDate.now(zona) : p.inicio());
            return assinaturas.save(a).getId();
        });
    }

    /**
     * Grava a assinatura e já gera (e envia ao Asaas) a primeira cobrança se ela vencer dentro
     * da janela de antecedência.
     *
     * @return a assinatura e, se gerada agora, a primeira cobrança
     */
    public Resultado criarEGerarCobranca(UUID tenantId, Pedido p) {
        UUID id = criar(tenantId, p);
        Assinatura criada = carregar(id, tenantId);
        List<UUID> geradas = gerador.gerarPara(criada, LocalDate.now(zona));
        geradas.forEach(integracao::enviar);
        Optional<Cobranca> primeira = geradas.isEmpty() ? Optional.empty()
                : tx.execute(s -> cobrancas.findById(geradas.getFirst()));
        return new Resultado(criada, primeira == null ? Optional.empty() : primeira);
    }

    public record Resultado(Assinatura assinatura, Optional<Cobranca> primeiraCobranca) {
    }

    public Assinatura carregar(UUID id, UUID tenantId) {
        return tx.execute(s -> assinaturas.buscarCompleta(id, tenantId)
                .orElseThrow(() -> new NotFoundException("Assinatura não encontrada")));
    }
}
