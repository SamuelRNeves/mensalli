package dev.samuelneves.mensalli.asaas;

import dev.samuelneves.mensalli.asaas.AsaasDtos.*;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.stream.Collectors;

/**
 * Cliente da API do Asaas para UM tenant (cada negócio usa a própria conta Asaas).
 * Instâncias são criadas pelo {@link AsaasClientFactory}.
 */
public class AsaasClient {

    private final RestClient http;

    AsaasClient(RestClient.Builder builder, String baseUrl, String apiKey) {
        this.http = builder
                .baseUrl(baseUrl)
                .defaultHeader("access_token", apiKey)
                .defaultHeader("User-Agent", "Mensalli/0.1")
                .defaultStatusHandler(HttpStatusCode::isError, (req, res) -> {
                    String detalhe;
                    try {
                        detalhe = new String(res.getBody().readAllBytes());
                    } catch (Exception e) {
                        detalhe = "";
                    }
                    throw new AsaasException("Asaas respondeu " + res.getStatusCode().value() + ": "
                            + resumir(detalhe), res.getStatusCode().value());
                })
                .build();
    }

    public CustomerResponse criarCliente(CustomerRequest req) {
        return post("/customers", req, CustomerResponse.class);
    }

    public PaymentResponse criarCobranca(PaymentRequest req) {
        return post("/payments", req, PaymentResponse.class);
    }

    public void removerCobranca(String paymentId) {
        try {
            http.delete().uri("/payments/{id}", paymentId).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new AsaasException("Falha de comunicação com o Asaas: " + e.getMessage(), 0);
        }
    }

    /** Chamada leve usada para validar se a chave de API funciona. */
    public void testarConexao() {
        try {
            http.get().uri("/customers?limit=1").retrieve().body(ListResponse.class);
        } catch (RestClientException e) {
            throw new AsaasException("Falha de comunicação com o Asaas: " + e.getMessage(), 0);
        }
    }

    private <T> T post(String uri, Object body, Class<T> tipo) {
        try {
            return http.post().uri(uri).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(tipo);
        } catch (RestClientException e) {
            throw new AsaasException("Falha de comunicação com o Asaas: " + e.getMessage(), 0);
        }
    }

    private static String resumir(String corpo) {
        // Tenta extrair só as descrições de erro do JSON do Asaas, sem depender de ObjectMapper
        if (corpo == null || corpo.isBlank()) return "(sem detalhes)";
        var matcher = java.util.regex.Pattern.compile("\"description\"\\s*:\\s*\"([^\"]*)\"").matcher(corpo);
        String descricoes = matcher.results().map(m -> m.group(1)).collect(Collectors.joining("; "));
        if (!descricoes.isEmpty()) return descricoes;
        return corpo.length() > 300 ? corpo.substring(0, 300) : corpo;
    }
}
