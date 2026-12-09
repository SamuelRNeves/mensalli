package dev.samuelneves.mensalli.aluno;

import dev.samuelneves.mensalli.assinatura.Assinatura;
import dev.samuelneves.mensalli.assinatura.AssinaturaRepository;
import dev.samuelneves.mensalli.assinatura.StatusAssinatura;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.common.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/alunos")
public class AlunoController {

    private final AlunoRepository alunos;
    private final AssinaturaRepository assinaturas;
    private final CurrentUser currentUser;

    public AlunoController(AlunoRepository alunos, AssinaturaRepository assinaturas, CurrentUser currentUser) {
        this.alunos = alunos;
        this.assinaturas = assinaturas;
        this.currentUser = currentUser;
    }

    public record AlunoRequest(
            @NotBlank(message = "Informe o nome do aluno") @Size(max = 120) String nome,
            String cpf,
            @Email(message = "E-mail inválido") String email,
            String telefone
    ) {
    }

    public record AssinaturaResumo(UUID id, String plano, BigDecimal valor, int diaVencimento) {
    }

    public record AlunoResponse(UUID id, String nome, String cpf, String email, String telefone,
                                boolean ativo, AssinaturaResumo assinatura) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<AlunoResponse> listar() {
        UUID tenantId = currentUser.tenantId();
        Map<UUID, Assinatura> ativas = assinaturas.listarPorStatus(tenantId, StatusAssinatura.ATIVA).stream()
                .collect(Collectors.toMap(a -> a.getAluno().getId(), Function.identity()));
        return alunos.findByTenantIdOrderByNomeAsc(tenantId).stream()
                .map(a -> toResponse(a, ativas.get(a.getId())))
                .toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public AlunoResponse buscar(@PathVariable UUID id) {
        return toResponse(buscarDoTenant(id), null);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public AlunoResponse criar(@Valid @RequestBody AlunoRequest req) {
        Aluno aluno = new Aluno();
        aluno.setTenantId(currentUser.tenantId());
        aplicar(aluno, req);
        return toResponse(alunos.save(aluno), null);
    }

    @PutMapping("/{id}")
    @Transactional
    public AlunoResponse atualizar(@PathVariable UUID id, @Valid @RequestBody AlunoRequest req) {
        Aluno aluno = buscarDoTenant(id);
        aplicar(aluno, req);
        return toResponse(aluno, null);
    }

    /** Desativa o aluno. Exige que a assinatura ativa seja cancelada antes. */
    @PostMapping("/{id}/desativar")
    @Transactional
    public AlunoResponse desativar(@PathVariable UUID id) {
        Aluno aluno = buscarDoTenant(id);
        if (assinaturas.existsByAlunoIdAndStatus(id, StatusAssinatura.ATIVA)) {
            throw new BusinessException("Cancele a assinatura ativa antes de desativar o aluno");
        }
        aluno.setAtivo(false);
        return toResponse(aluno, null);
    }

    @PostMapping("/{id}/reativar")
    @Transactional
    public AlunoResponse reativar(@PathVariable UUID id) {
        Aluno aluno = buscarDoTenant(id);
        aluno.setAtivo(true);
        return toResponse(aluno, null);
    }

    private Aluno buscarDoTenant(UUID id) {
        return alunos.findByIdAndTenantId(id, currentUser.tenantId())
                .orElseThrow(() -> new NotFoundException("Aluno não encontrado"));
    }

    private void aplicar(Aluno aluno, AlunoRequest req) {
        String cpf = somenteDigitos(req.cpf());
        if (cpf != null && cpf.length() != 11 && cpf.length() != 14) {
            throw new BusinessException("CPF/CNPJ deve ter 11 ou 14 dígitos");
        }
        String telefone = somenteDigitos(req.telefone());
        if (telefone != null && (telefone.length() < 10 || telefone.length() > 11)) {
            throw new BusinessException("Telefone deve ter DDD + número (10 ou 11 dígitos)");
        }
        // Se o CPF mudou, o cliente no Asaas precisa ser recriado
        if (aluno.getCpf() != null && !aluno.getCpf().equals(cpf)) {
            aluno.setAsaasCustomerId(null);
        }
        aluno.setNome(req.nome().trim());
        aluno.setCpf(cpf);
        aluno.setEmail(req.email() == null || req.email().isBlank() ? null : req.email().trim().toLowerCase());
        aluno.setTelefone(telefone);
    }

    static String somenteDigitos(String valor) {
        if (valor == null) return null;
        String d = valor.replaceAll("\\D", "");
        return d.isEmpty() ? null : d;
    }

    private AlunoResponse toResponse(Aluno a, Assinatura ass) {
        AssinaturaResumo resumo = ass == null ? null : new AssinaturaResumo(
                ass.getId(), ass.getPlano().getNome(), ass.getPlano().getValor(), ass.getDiaVencimento());
        return new AlunoResponse(a.getId(), a.getNome(), a.getCpf(), a.getEmail(), a.getTelefone(), a.isAtivo(), resumo);
    }
}
