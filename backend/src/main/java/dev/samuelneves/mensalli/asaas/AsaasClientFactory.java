package dev.samuelneves.mensalli.asaas;

import dev.samuelneves.mensalli.common.CryptoService;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.tenant.AsaasAmbiente;
import dev.samuelneves.mensalli.tenant.Tenant;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Optional;

@Component
public class AsaasClientFactory {

    private final RestClient.Builder builder;
    private final CryptoService crypto;
    private final MensalliProperties props;

    public AsaasClientFactory(RestClient.Builder builder, CryptoService crypto, MensalliProperties props) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(20));
        this.builder = builder.requestFactory(requestFactory);
        this.crypto = crypto;
        this.props = props;
    }

    /** Cliente para o tenant, ou vazio se ele ainda não configurou o Asaas (modo manual). */
    public Optional<AsaasClient> para(Tenant tenant) {
        if (!tenant.isAsaasConfigurado()) return Optional.empty();
        return Optional.of(criar(crypto.decrypt(tenant.getAsaasApiKeyEnc()), tenant.getAsaasAmbiente()));
    }

    public AsaasClient criar(String apiKey, AsaasAmbiente ambiente) {
        String url = ambiente == AsaasAmbiente.PRODUCAO
                ? props.asaas().productionUrl()
                : props.asaas().sandboxUrl();
        // clone() evita que configurações de um tenant vazem para o builder compartilhado
        return new AsaasClient(builder.clone(), url, apiKey);
    }
}
