package dev.samuelneves.mensalli.asaas;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Contratos da API v3 do Asaas usados pelo Mensalli (apenas os campos necessários). */
public final class AsaasDtos {

    private AsaasDtos() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CustomerRequest(String name, String cpfCnpj, String email, String mobilePhone,
                                  String externalReference, Boolean notificationDisabled) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CustomerResponse(String id) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PaymentRequest(String customer, String billingType, BigDecimal value, LocalDate dueDate,
                                 String description, String externalReference) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PaymentResponse(String id, String status, String invoiceUrl) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ListResponse(Integer totalCount) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ErrorResponse(List<ErrorItem> errors) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ErrorItem(String code, String description) {
    }

    /** Corpo do webhook de cobranças enviado pelo Asaas. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WebhookPayload(String id, String event, WebhookPayment payment) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WebhookPayment(String id, String status, String externalReference, String billingType,
                                 String paymentDate, String clientPaymentDate, String confirmedDate) {
    }
}
