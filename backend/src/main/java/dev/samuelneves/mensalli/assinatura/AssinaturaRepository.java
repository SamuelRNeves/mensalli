package dev.samuelneves.mensalli.assinatura;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssinaturaRepository extends JpaRepository<Assinatura, UUID> {

    @Query("""
            select a from Assinatura a
            join fetch a.aluno join fetch a.plano
            where a.tenantId = :tenantId and a.status = :status
            order by a.aluno.nome
            """)
    List<Assinatura> listarPorStatus(@Param("tenantId") UUID tenantId, @Param("status") StatusAssinatura status);

    /** Todas as assinaturas ativas de todos os tenants — usado pelo agendador. */
    @Query("""
            select a from Assinatura a
            join fetch a.aluno join fetch a.plano
            where a.status = dev.samuelneves.mensalli.assinatura.StatusAssinatura.ATIVA
            and a.aluno.ativo = true
            """)
    List<Assinatura> ativasDeTodosOsTenants();

    @Query("""
            select a from Assinatura a
            join fetch a.aluno join fetch a.plano
            where a.tenantId = :tenantId
            and a.status = dev.samuelneves.mensalli.assinatura.StatusAssinatura.ATIVA
            and a.aluno.ativo = true
            """)
    List<Assinatura> ativasDoTenant(@Param("tenantId") UUID tenantId);

    @Query("""
            select a from Assinatura a
            join fetch a.aluno join fetch a.plano
            where a.id = :id and a.tenantId = :tenantId
            """)
    Optional<Assinatura> buscarCompleta(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    Optional<Assinatura> findByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByAlunoIdAndStatus(UUID alunoId, StatusAssinatura status);
}
