package dev.samuelneves.mensalli.lembrete;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Textos dos e-mails da régua. HTML simples, com estilos inline e tabela de layout,
 * porque é o que funciona no Gmail, Outlook e apps de celular. Sempre com versão em texto puro.
 */
public final class ModelosEmail {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ModelosEmail() {
    }

    public record Dados(String negocio, String aluno, BigDecimal valor, LocalDate vencimento,
                        String linkPagamento, LocalDate hoje) {
    }

    public record Mensagem(String assunto, String html, String texto) {
    }

    public static Mensagem montar(EtapaLembrete etapa, Dados d) {
        String nome = primeiroNome(d.aluno());
        String valor = brl(d.valor());
        String venc = d.vencimento().format(DATA);
        long dias = Math.abs(java.time.temporal.ChronoUnit.DAYS.between(d.hoje(), d.vencimento()));

        String assunto;
        String titulo;
        String corpo;
        boolean mostrarBotao = d.linkPagamento() != null;
        switch (etapa) {
            case ANTES -> {
                assunto = "Sua mensalidade vence em " + dias + (dias == 1 ? " dia" : " dias");
                titulo = "Sua mensalidade vence em " + venc;
                corpo = "Oi, " + nome + "! Este é um lembrete da mensalidade de " + valor + ", com vencimento em "
                        + venc + ". Se preferir, você já pode pagar por Pix ou boleto.";
            }
            case NO_DIA -> {
                assunto = "Sua mensalidade vence hoje";
                titulo = "Sua mensalidade vence hoje";
                corpo = "Oi, " + nome + "! A mensalidade de " + valor + " vence hoje (" + venc
                        + "). Pagando por Pix, a confirmação é na hora.";
            }
            case ATRASO_1, ATRASO_2 -> {
                assunto = etapa == EtapaLembrete.ATRASO_1
                        ? "Mensalidade em aberto desde " + venc
                        : "Lembrete: mensalidade de " + valor + " em aberto";
                titulo = "Mensalidade em aberto";
                corpo = "Oi, " + nome + ". Ainda não identificamos o pagamento da mensalidade de " + valor
                        + ", que venceu em " + venc + ". Se já pagou, pode desconsiderar este aviso.";
            }
            case RECIBO -> {
                assunto = "Pagamento recebido: " + valor;
                titulo = "Pagamento recebido";
                corpo = "Oi, " + nome + "! Confirmamos o pagamento da mensalidade de " + valor
                        + " com vencimento em " + venc + ". Obrigado!";
                mostrarBotao = false;
            }
            default -> throw new IllegalArgumentException("Etapa sem modelo: " + etapa);
        }
        assunto = assunto + " | " + d.negocio();

        String texto = corpo
                + (mostrarBotao ? "\n\nPagar agora: " + d.linkPagamento() : "")
                + "\n\nDúvidas? É só responder este e-mail.\n" + d.negocio();

        String html = """
                <!doctype html>
                <html lang="pt-BR"><body style="margin:0;padding:0;background:#f3f5f8;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f3f5f8;padding:24px 12px;">
                <tr><td align="center">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border:1px solid #e1e5eb;border-radius:10px;font-family:Arial,Helvetica,sans-serif;color:#14202e;">
                  <tr><td style="background:#0f2240;color:#ffffff;padding:16px 24px;border-radius:10px 10px 0 0;font-size:15px;font-weight:bold;">%s</td></tr>
                  <tr><td style="padding:28px 24px 8px;">
                    <p style="margin:0 0 6px;font-size:20px;font-weight:bold;">%s</p>
                    <p style="margin:0 0 20px;font-size:28px;font-weight:bold;color:#0f2240;">%s</p>
                    <p style="margin:0 0 24px;font-size:15px;line-height:1.55;color:#4a5768;">%s</p>
                    %s
                  </td></tr>
                  <tr><td style="padding:16px 24px 24px;font-size:13px;line-height:1.5;color:#6f7b8b;border-top:1px solid #e1e5eb;">
                    Dúvidas? É só responder este e-mail.<br>Mensagem enviada por %s pelo Mensalli.
                  </td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(
                esc(d.negocio()), esc(titulo), esc(valor), esc(corpo),
                mostrarBotao ? botao(d.linkPagamento()) : "",
                esc(d.negocio()));

        return new Mensagem(assunto, html, texto);
    }

    private static String botao(String link) {
        return """
                <table role="presentation" cellpadding="0" cellspacing="0" style="margin:0 0 20px;"><tr>
                <td style="background:#0f2240;border-radius:6px;">
                <a href="%s" style="display:inline-block;padding:13px 26px;color:#ffffff;font-size:15px;font-weight:bold;text-decoration:none;">Pagar com Pix ou boleto</a>
                </td></tr></table>
                """.formatted(esc(link));
    }

    static String primeiroNome(String nome) {
        String n = nome == null ? "" : nome.trim();
        int espaco = n.indexOf(' ');
        return espaco > 0 ? n.substring(0, espaco) : n;
    }

    static String brl(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor).replace('\u00a0', ' ').replace('\u202f', ' ');
    }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
