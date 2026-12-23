package dev.samuelneves.mensalli.aluno;

/** Como o aluno entrou no sistema. */
public enum OrigemAluno {
    MANUAL,      // cadastrado pelo dono na tela de alunos
    LINK,        // se matriculou pelo link público
    IMPORTACAO   // veio de planilha
}
