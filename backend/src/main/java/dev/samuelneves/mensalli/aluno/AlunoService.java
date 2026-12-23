package dev.samuelneves.mensalli.aluno;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Cadastro de alunos compartilhado entre a tela, o link de matrícula e a importação. */
@Service
public class AlunoService {

    private final AlunoRepository alunos;

    public AlunoService(AlunoRepository alunos) {
        this.alunos = alunos;
    }

    @Transactional
    public Aluno criar(UUID tenantId, DadosAluno dados, OrigemAluno origem, boolean comConsentimento) {
        Aluno a = new Aluno();
        a.setTenantId(tenantId);
        a.aplicar(dados);
        a.setOrigem(origem);
        if (comConsentimento) a.setConsentimentoEm(OffsetDateTime.now());
        return alunos.save(a);
    }

    /**
     * Procura um aluno que pareça ser a mesma pessoa: mesmo CPF, ou mesmo nome com o mesmo
     * telefone ou e-mail. Telefone ou e-mail sozinhos não bastam — irmãos costumam usar o do responsável.
     */
    @Transactional(readOnly = true)
    public Optional<Aluno> buscarDuplicado(UUID tenantId, DadosAluno d) {
        if (d.cpf() != null) {
            Optional<Aluno> porCpf = alunos.findFirstByTenantIdAndCpf(tenantId, d.cpf());
            if (porCpf.isPresent()) return porCpf;
        }
        return alunos.findByTenantIdAndNomeIgnoreCase(tenantId, d.nome()).stream()
                .filter(a -> (d.telefone() != null && Objects.equals(a.getTelefone(), d.telefone()))
                        || (d.email() != null && Objects.equals(a.getEmail(), d.email())))
                .findFirst();
    }
}
