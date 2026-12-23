package dev.samuelneves.mensalli.tenant;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TenantRepository extends JpaRepository<Tenant, UUID> {

    java.util.Optional<Tenant> findByMatriculaSlug(String matriculaSlug);
}
