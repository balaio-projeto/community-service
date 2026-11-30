package br.com.balaio.community.shared.exception;

public class AcessoNegadoException extends CommunityException {
    public AcessoNegadoException() {
        this("Sua conta não tem permissão para realizar esta ação.");
    }

    public AcessoNegadoException(String mensagem) {
        super("SEM_PERMISSAO", mensagem);
    }
}
