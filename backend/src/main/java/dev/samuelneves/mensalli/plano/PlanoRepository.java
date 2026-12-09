package dev.samuelneves.mensalli.plano;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlanoRepository extends JpaRepository<Plano, UUID> {

    List<Plano> findByTenantIdOrderByNomeAsc(UUID tenantId);

    Optional<Plano> findByIdAndTenantId(UUID id, UUID tenantId);
}
