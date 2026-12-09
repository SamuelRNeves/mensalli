package dev.samuelneves.mensalli.webhook;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Registro de cada evento recebido — a constraint única (provedor, evento_id) garante idempotência. */
@Entity
@Table(name = "webhook_evento")
public class WebhookEvento {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String provedor;

    @Column(name = "evento_id", nullable = false)
    private String eventoId;

    @Column(nullable = false)
    private String tipo;

    @Column(name = "payment_id")
    private String paymentId;

    @Column(name = "recebido_em", nullable = false)
    private OffsetDateTime recebidoEm;

    protected WebhookEvento() {
    }

    public WebhookEvento(UUID tenantId, String provedor, String eventoId, String tipo, String paymentId) {
        this.tenantId = tenantId;
        this.provedor = provedor;
        this.eventoId = eventoId;
        this.tipo = tipo;
        this.paymentId = paymentId;
        this.recebidoEm = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
}
