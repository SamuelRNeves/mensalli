package dev.samuelneves.mensalli.aluno;

import dev.samuelneves.mensalli.common.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DadosAlunoTest {

    @Test
    void limpaEFormataOsCampos() {
        var d = DadosAluno.normalizar("  Carla   Mendes ", "529.982.247-25", " Carla@Email.COM ", "(61) 99999-8888");
        assertThat(d.nome()).isEqualTo("Carla Mendes");
        assertThat(d.cpf()).isEqualTo("52998224725");
        assertThat(d.email()).isEqualTo("carla@email.com");
        assertThat(d.telefone()).isEqualTo("61999998888");
    }

    @Test
    void aceitaTelefoneComCodigoDoPaisOuZero() {
        assertThat(DadosAluno.normalizar("Ana", null, null, "+55 61 99999-8888").telefone()).isEqualTo("61999998888");
        assertThat(DadosAluno.normalizar("Ana", null, null, "061 3333-4444").telefone()).isEqualTo("6133334444");
    }

    @Test
    void camposOpcionaisVaziosViramNulos() {
        var d = DadosAluno.normalizar("Ana", " ", "", null);
        assertThat(d.cpf()).isNull();
        assertThat(d.email()).isNull();
        assertThat(d.telefone()).isNull();
    }

    @Test
    void rejeitaCpfComDigitoErrado() {
        assertThatThrownBy(() -> DadosAluno.normalizar("Ana", "529.982.247-26", null, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("CPF inválido");
        assertThatThrownBy(() -> DadosAluno.normalizar("Ana", "111.111.111-11", null, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void validaCnpj() {
        assertThat(DadosAluno.cnpjValido("11222333000181")).isTrue();
        assertThat(DadosAluno.cnpjValido("11222333000182")).isFalse();
    }

    @Test
    void rejeitaEmailETelefoneInvalidos() {
        assertThatThrownBy(() -> DadosAluno.normalizar("Ana", null, "ana@", null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> DadosAluno.normalizar("Ana", null, null, "9999-8888")).isInstanceOf(BusinessException.class);
    }

    @Test
    void exigeNome() {
        assertThatThrownBy(() -> DadosAluno.normalizar(" ", null, null, null)).isInstanceOf(BusinessException.class);
    }
}
