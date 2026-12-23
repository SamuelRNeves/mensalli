package dev.samuelneves.mensalli.aluno;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlunoRepository extends JpaRepository<Aluno, UUID> {

    List<Aluno> findByTenantIdOrderByNomeAsc(UUID tenantId);

    Optional<Aluno> findByIdAndTenantId(UUID id, UUID tenantId);

    long countByTenantIdAndAtivoTrue(UUID tenantId);

    long countByTenantIdAndAtivoTrueAndEmailIsNull(UUID tenantId);

    Optional<Aluno> findFirstByTenantIdAndCpf(UUID tenantId, String cpf);

    List<Aluno> findByTenantIdAndNomeIgnoreCase(UUID tenantId, String nome);
}
