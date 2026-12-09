package dev.samuelneves.mensalli.common;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CryptoServiceTest {

    private final CryptoService crypto = new CryptoService(
            Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));

    @Test
    void criptografaEDescriptografa() {
        String cifrado = crypto.encrypt("$aact_chave_de_teste");
        assertThat(cifrado).doesNotContain("chave_de_teste");
        assertThat(crypto.decrypt(cifrado)).isEqualTo("$aact_chave_de_teste");
    }

    @Test
    void mesmoTextoGeraCifrasDiferentes() {
        assertThat(crypto.encrypt("abc")).isNotEqualTo(crypto.encrypt("abc"));
    }

    @Test
    void rejeitaChaveComTamanhoErrado() {
        assertThatThrownBy(() -> new CryptoService(Base64.getEncoder().encodeToString("curta".getBytes())))
                .isInstanceOf(IllegalStateException.class);
    }
}
