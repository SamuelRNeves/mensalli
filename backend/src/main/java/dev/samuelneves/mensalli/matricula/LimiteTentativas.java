package dev.samuelneves.mensalli.matricula;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite simples de tentativas por chave (IP + link), em memória. Protege o formulário público
 * de matrícula contra robôs enchendo o cadastro de alguém. Suficiente para uma instância só;
 * com várias instâncias, trocar por Redis.
 */
@Component
public class LimiteTentativas {

    static final int MAXIMO = 5;
    static final Duration JANELA = Duration.ofMinutes(10);

    private final Map<String, Deque<Instant>> tentativas = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired // dois construtores: este é o do Spring; o outro é para testes
    public LimiteTentativas() {
        this(Clock.systemUTC());
    }

    LimiteTentativas(Clock clock) {
        this.clock = clock;
    }

    /** @return true se a tentativa pode seguir; false se a chave estourou o limite na janela */
    public boolean permitir(String chave) {
        Instant agora = clock.instant();
        Deque<Instant> fila = tentativas.computeIfAbsent(chave, k -> new ArrayDeque<>());
        synchronized (fila) {
            while (!fila.isEmpty() && fila.peekFirst().isBefore(agora.minus(JANELA))) fila.pollFirst();
            if (fila.size() >= MAXIMO) return false;
            fila.addLast(agora);
        }
        if (tentativas.size() > 10_000) tentativas.clear(); // evita crescer sem limite
        return true;
    }
}
