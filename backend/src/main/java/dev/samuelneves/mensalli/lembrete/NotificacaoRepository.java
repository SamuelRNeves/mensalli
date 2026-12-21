package dev.samuelneves.mensalli.lembrete;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface NotificacaoRepository extends JpaRepository<Notificacao, UUID> {

    boolean existsByCobrancaIdAndEtapaAndCanal(UUID cobrancaId, EtapaLembrete etapa, String canal);

    /** Últimos lembretes do negócio, com o nome do aluno, para o histórico na tela. */
    @Query("""
            select new dev.samuelneves.mensalli.lembrete.HistoricoLembrete(
                n.id, n.criadoEm, n.etapa, n.status, n.destino, n.erro, a.nome)
            from Notificacao n, dev.samuelneves.mensalli.aluno.Aluno a
            where a.id = n.alunoId and n.tenantId = :tenantId
            order by n.criadoEm desc
            limit 50
            """)
    List<HistoricoLembrete> historico(@Param("tenantId") UUID tenantId);
}
