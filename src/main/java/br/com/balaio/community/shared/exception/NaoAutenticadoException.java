package br.com.balaio.community.shared.exception;

public class NaoAutenticadoException extends CommunityException {
    public NaoAutenticadoException() {
        super("NAO_AUTENTICADO", "Entre na sua conta para continuar.");
    }
}
