package dev.samuelneves.mensalli.lembrete;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * Envia e-mails pelo SMTP configurado. Sem SMTP (SPRING_MAIL_HOST vazio), entra em modo simulado:
 * nada sai, mas o lembrete é registrado e aparece no log — útil em desenvolvimento.
 */
@Component
public class EnvioEmail {

    private static final Logger log = LoggerFactory.getLogger(EnvioEmail.class);

    public enum Resultado { ENVIADO, SIMULADO }

    private final JavaMailSender mailSender; // null quando não há SMTP configurado
    private final String remetente;

    public EnvioEmail(ObjectProvider<JavaMailSender> mailSender, @Value("${mensalli.mail.from}") String remetente) {
        this.mailSender = mailSender.getIfAvailable();
        this.remetente = remetente;
    }

    public boolean isEnvioReal() {
        return mailSender != null;
    }

    /**
     * @param responderPara e-mail do dono do negócio: quando o aluno responde, a resposta vai para ele
     * @throws FalhaEnvioException se o servidor de e-mail recusar
     */
    public Resultado enviar(String para, String responderPara, String nomeRemetente, ModelosEmail.Mensagem msg) {
        if (mailSender == null) {
            log.info("[e-mail simulado] para={} assunto=\"{}\"", para, msg.assunto());
            return Resultado.SIMULADO;
        }
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(mime, true, "UTF-8");
            h.setFrom(remetenteComNome(nomeRemetente));
            h.setTo(para);
            if (responderPara != null) h.setReplyTo(responderPara);
            h.setSubject(msg.assunto());
            h.setText(msg.texto(), msg.html());
            mailSender.send(mime);
            return Resultado.ENVIADO;
        } catch (MessagingException | MailException e) {
            throw new FalhaEnvioException(e.getMessage());
        }
    }

    /** "Studio Movimento <nao-responda@...>": o aluno vê o nome do negócio, não "Mensalli". */
    private String remetenteComNome(String nome) {
        int i = remetente.indexOf('<');
        String endereco = i >= 0 ? remetente.substring(i) : "<" + remetente.trim() + ">";
        String limpo = nome == null ? "" : nome.replaceAll("[\"<>\\r\\n]", "").trim();
        return limpo.isEmpty() ? remetente : "\"" + limpo + "\" " + endereco;
    }

    public static class FalhaEnvioException extends RuntimeException {
        public FalhaEnvioException(String message) {
            super(message);
        }
    }
}
