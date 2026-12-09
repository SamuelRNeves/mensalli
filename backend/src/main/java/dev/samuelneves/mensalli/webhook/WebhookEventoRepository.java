package dev.samuelneves.mensalli.webhook;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WebhookEventoRepository extends JpaRepository<WebhookEvento, UUID> {

    boolean existsByProvedorAndEventoId(String provedor, String eventoId);
}
