package dev.samuelneves.mensalli.aluno;

import dev.samuelneves.mensalli.common.BusinessException;

import java.util.regex.Pattern;

/**
 * Dados de cadastro do aluno já limpos e validados. Usado no cadastro manual,
 * na matrícula pelo link e na importação de planilha — as três entradas seguem as mesmas regras.
 */
public record DadosAluno(String nome, String cpf, String email, String telefone) {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");

    /** @throws BusinessException com a mensagem para o usuário quando algum campo é inválido */
    public static DadosAluno normalizar(String nome, String cpf, String email, String telefone) {
        String n = nome == null ? "" : nome.trim().replaceAll("\\s+", " ");
        if (n.length() < 2) throw new BusinessException("Informe o nome do aluno");
        if (n.length() > 120) throw new BusinessException("Nome muito longo (máximo 120 caracteres)");

        String doc = somenteDigitos(cpf);
        if (doc != null) {
            if (doc.length() == 11 && !cpfValido(doc)) throw new BusinessException("CPF inválido: " + cpf.trim());
            if (doc.length() == 14 && !cnpjValido(doc)) throw new BusinessException("CNPJ inválido: " + cpf.trim());
            if (doc.length() != 11 && doc.length() != 14) {
                throw new BusinessException("CPF deve ter 11 dígitos: " + cpf.trim());
            }
        }

        String mail = email == null || email.isBlank() ? null : email.trim().toLowerCase();
        if (mail != null && (mail.length() > 180 || !EMAIL.matcher(mail).matches())) {
            throw new BusinessException("E-mail inválido: " + email.trim());
        }

        String tel = somenteDigitos(telefone);
        if (tel != null && (tel.length() == 12 || tel.length() == 13) && tel.startsWith("55")) {
            tel = tel.substring(2); // número com código do país (+55)
        }
        if (tel != null && tel.startsWith("0")) tel = tel.substring(1); // "061 9..."
        if (tel != null && (tel.length() < 10 || tel.length() > 11)) {
            throw new BusinessException("Telefone deve ter DDD + número: " + telefone.trim());
        }
        return new DadosAluno(n, doc, mail, tel);
    }

    static String somenteDigitos(String valor) {
        if (valor == null) return null;
        String d = valor.replaceAll("\\D", "");
        return d.isEmpty() ? null : d;
    }

    static boolean cpfValido(String cpf) {
        if (cpf.chars().distinct().count() == 1) return false; // 111.111.111-11 etc.
        int d1 = digitoCpf(cpf, 9);
        int d2 = digitoCpf(cpf, 10);
        return d1 == cpf.charAt(9) - '0' && d2 == cpf.charAt(10) - '0';
    }

    private static int digitoCpf(String cpf, int tamanho) {
        int soma = 0;
        for (int i = 0; i < tamanho; i++) soma += (cpf.charAt(i) - '0') * (tamanho + 1 - i);
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    static boolean cnpjValido(String cnpj) {
        if (cnpj.chars().distinct().count() == 1) return false;
        int[] p1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        int[] p2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        return digitoCnpj(cnpj, p1) == cnpj.charAt(12) - '0' && digitoCnpj(cnpj, p2) == cnpj.charAt(13) - '0';
    }

    private static int digitoCnpj(String cnpj, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < pesos.length; i++) soma += (cnpj.charAt(i) - '0') * pesos[i];
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
