package dev.samuelneves.mensalli.cobranca;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CobrancaRepository extends JpaRepository<Cobranca, UUID> {

    boolean existsByAssinaturaIdAndCompetencia(UUID assinaturaId, String competencia);

    Optional<Cobranca> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Cobranca> findByAsaasPaymentId(String asaasPaymentId);

    /** Cobranças em aberto de todos os negócios com a régua ligada, para o envio diário de lembretes. */
    @Query("""
            select c from Cobranca c join fetch c.aluno
            where c.status in (dev.samuelneves.mensalli.cobranca.StatusCobranca.PENDENTE,
                               dev.samuelneves.mensalli.cobranca.StatusCobranca.VENCIDA)
            and c.vencimento between :de and :ate
            and c.aluno.email is not null
            and c.tenantId in (select t.id from Tenant t where t.regua.ativa = true)
            """)
    List<Cobranca> emAbertoParaLembrete(@Param("de") LocalDate de, @Param("ate") LocalDate ate);

    @Query("""
            select c from Cobranca c join fetch c.aluno
            where c.tenantId = :tenantId
            and c.status in :status
            and c.vencimento between :de and :ate
            order by c.vencimento, c.aluno.nome
            """)
    List<Cobranca> listar(@Param("tenantId") UUID tenantId,
                          @Param("status") Collection<StatusCobranca> status,
                          @Param("de") LocalDate de,
                          @Param("ate") LocalDate ate);

    /** Cobranças sem link no Asaas (falha de integração ou tenant configurou o Asaas depois). */
    @Query("""
            select c.id from Cobranca c
            where c.tenantId = :tenantId and c.asaasPaymentId is null
            and c.status in (dev.samuelneves.mensalli.cobranca.StatusCobranca.PENDENTE,
                             dev.samuelneves.mensalli.cobranca.StatusCobranca.VENCIDA)
            """)
    List<UUID> semIntegracao(@Param("tenantId") UUID tenantId);

    /** Marca como vencidas as pendentes com vencimento já passado (vale também sem Asaas). */
    @Modifying
    @Query("""
            update Cobranca c set c.status = dev.samuelneves.mensalli.cobranca.StatusCobranca.VENCIDA,
                                  c.atualizadoEm = :agora
            where c.status = dev.samuelneves.mensalli.cobranca.StatusCobranca.PENDENTE
            and c.vencimento < :hoje
            """)
    int marcarVencidas(@Param("hoje") LocalDate hoje, @Param("agora") OffsetDateTime agora);

    // ---- consultas do dashboard ----

    @Query("""
            select coalesce(sum(c.valor), 0) from Cobranca c
            where c.tenantId = :tenantId
            and c.status = dev.samuelneves.mensalli.cobranca.StatusCobranca.PAGA
            and c.pagoEm >= :de and c.pagoEm < :ate
            """)
    BigDecimal totalRecebido(@Param("tenantId") UUID tenantId,
                             @Param("de") OffsetDateTime de, @Param("ate") OffsetDateTime ate);

    @Query("""
            select coalesce(sum(c.valor), 0) from Cobranca c
            where c.tenantId = :tenantId and c.status = :status
            and c.vencimento between :de and :ate
            """)
    BigDecimal totalPorStatusEVencimento(@Param("tenantId") UUID tenantId, @Param("status") StatusCobranca status,
                                         @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    @Query("""
            select coalesce(sum(c.valor), 0) from Cobranca c
            where c.tenantId = :tenantId
            and c.status = dev.samuelneves.mensalli.cobranca.StatusCobranca.VENCIDA
            """)
    BigDecimal totalVencido(@Param("tenantId") UUID tenantId);

    @Query("""
            select new dev.samuelneves.mensalli.cobranca.Inadimplente(
                c.aluno.id, c.aluno.nome, c.aluno.telefone, count(c), sum(c.valor), min(c.vencimento))
            from Cobranca c
            where c.tenantId = :tenantId
            and c.status = dev.samuelneves.mensalli.cobranca.StatusCobranca.VENCIDA
            group by c.aluno.id, c.aluno.nome, c.aluno.telefone
            order by min(c.vencimento)
            """)
    List<Inadimplente> inadimplentes(@Param("tenantId") UUID tenantId);
}
