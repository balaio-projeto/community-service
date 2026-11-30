package br.com.balaio.community.mediacao.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

import br.com.balaio.community.shared.exception.ConflitoException;
import br.com.balaio.community.shared.exception.RequisicaoInvalidaException;

public final class Mediacao {
    public static final int TAMANHO_MAXIMO_ASSUNTO = 160;
    public static final int MAXIMO_TENTATIVAS_ENTREGA = 10;
    public static final int TAMANHO_MINIMO_MOTIVO_DECISAO = 10;
    public static final int TAMANHO_MAXIMO_MOTIVO_DECISAO = 500;

    private final UUID id;
    private final UUID pedidoId;
    private final UUID compradorId;
    private final UUID artesaoId;
    private final String assunto;
    private final String relato;
    private final OffsetDateTime criadaEm;
    private EstadoMediacao estado;
    private DecisaoMediacao decisao;
    private String motivoDecisao;
    private UUID decisaoId;
    private int tentativasEntrega;
    private String ultimoErroEntrega;
    private OffsetDateTime atualizadaEm;
    private UUID canceladaPor;
    private OffsetDateTime canceladaEm;

    private Mediacao(Dados dados) {
        this.id = dados.id();
        this.pedidoId = dados.pedidoId();
        this.compradorId = dados.compradorId();
        this.artesaoId = dados.artesaoId();
        this.assunto = dados.assunto();
        this.relato = dados.relato();
        this.criadaEm = dados.criadaEm();
        this.estado = dados.estado();
        this.decisao = dados.decisao();
        this.motivoDecisao = dados.motivoDecisao();
        this.decisaoId = dados.decisaoId();
        this.tentativasEntrega = dados.tentativasEntrega();
        this.ultimoErroEntrega = dados.ultimoErroEntrega();
        this.atualizadaEm = dados.atualizadaEm();
        this.canceladaPor = dados.canceladaPor();
        this.canceladaEm = dados.canceladaEm();
    }

    public static Mediacao abrir(UUID pedidoId, UUID compradorId, String assunto, String relato,
            OffsetDateTime agora) {
        if (pedidoId == null || compradorId == null || estaVazio(assunto) || estaVazio(relato)
                || assunto.strip().length() > TAMANHO_MAXIMO_ASSUNTO) {
            throw new RequisicaoInvalidaException("Informe o pedido, o assunto e o relato para abrir a Mediação.");
        }
        return new Mediacao(new Dados(UUID.randomUUID(), pedidoId, compradorId, null, assunto.strip(),
                relato.strip(), EstadoMediacao.ABERTA, null, null, null, 0, null, agora, agora, null, null));
    }

    public Mediacao doArtesao(UUID artesaoDoPedido) {
        return new Mediacao(new Dados(id, pedidoId, compradorId, artesaoDoPedido, assunto, relato, estado, decisao,
                motivoDecisao, decisaoId, tentativasEntrega, ultimoErroEntrega, criadaEm, atualizadaEm, canceladaPor, canceladaEm));
    }

    public static Mediacao reconstituir(Dados dados) {
        return new Mediacao(dados);
    }

    public void iniciarAnalise(OffsetDateTime agora) {
        if (!estado.aceitaAnalise()) {
            throw new ConflitoException("MEDIACAO_CONFLITANTE", "Esta Mediação já foi decidida.");
        }
        estado = EstadoMediacao.EM_ANALISE;
        atualizadaEm = agora;
    }

    public void registrarDecisao(DecisaoMediacao escolhida, String motivo, OffsetDateTime agora) {
        var motivoValido = motivoDecisaoValido(escolhida, motivo);
        if (decisao == escolhida) {
            return;
        }
        if (decisao != null) {
            throw new ConflitoException("MEDIACAO_CONFLITANTE", "Outra decisão já foi registrada para esta Mediação. Atualize a página.");
        }
        if (!estado.aceitaAnalise()) {
            throw new ConflitoException("MEDIACAO_CONFLITANTE", "Esta Mediação foi cancelada e não pode mais ser decidida.");
        }
        decisao = escolhida;
        motivoDecisao = motivoValido;
        decisaoId = UUID.randomUUID();
        estado = EstadoMediacao.DECISAO_PENDENTE;
        atualizadaEm = agora;
    }

    public void cancelar(UUID autor, OffsetDateTime agora) {
        if (estaCancelada()) {
            return;
        }
        if (!estado.aceitaCancelamento()) {
            throw new ConflitoException("MEDIACAO_CONFLITANTE",
                    "Só é possível cancelar uma Mediação aberta ou em análise.");
        }
        estado = EstadoMediacao.CANCELADA;
        canceladaPor = autor;
        canceladaEm = agora;
        atualizadaEm = agora;
    }

    public boolean estaCancelada() {
        return estado == EstadoMediacao.CANCELADA;
    }

    public boolean abertaPor(UUID usuarioId) {
        return compradorId.equals(usuarioId);
    }

    public boolean aguardaEntregaDaDecisao() {
        return estado == EstadoMediacao.DECISAO_PENDENTE;
    }

    public void confirmarEntregaDaDecisao(OffsetDateTime agora) {
        estado = EstadoMediacao.DECIDIDA;
        tentativasEntrega = 0;
        ultimoErroEntrega = null;
        atualizadaEm = agora;
    }

    public void registrarFalhaTemporariaNaEntrega(String motivo, OffsetDateTime agora) {
        contarFalha(motivo, agora);
        if (tentativasEntrega >= MAXIMO_TENTATIVAS_ENTREGA) {
            estado = EstadoMediacao.FALHA_ENTREGA;
        }
    }

    public void registrarFalhaDefinitivaNaEntrega(String motivo, OffsetDateTime agora) {
        contarFalha(motivo, agora);
        estado = EstadoMediacao.FALHA_ENTREGA;
    }

    public boolean entregaFalhou() {
        return estado == EstadoMediacao.FALHA_ENTREGA;
    }

    public void reabrirEntregaDaDecisao(OffsetDateTime agora) {
        if (!entregaFalhou()) {
            throw new ConflitoException("MEDIACAO_CONFLITANTE", "Esta decisão já foi aplicada ao pedido e não precisa ser reenviada.");
        }
        estado = EstadoMediacao.DECISAO_PENDENTE;
        tentativasEntrega = 0;
        atualizadaEm = agora;
    }

    private void contarFalha(String motivo, OffsetDateTime agora) {
        tentativasEntrega++;
        ultimoErroEntrega = motivo;
        atualizadaEm = agora;
    }

    public UUID id() { return id; }
    public UUID pedidoId() { return pedidoId; }
    public UUID compradorId() { return compradorId; }
    public UUID artesaoId() { return artesaoId; }
    public String assunto() { return assunto; }
    public String relato() { return relato; }
    public OffsetDateTime criadaEm() { return criadaEm; }
    public EstadoMediacao estado() { return estado; }
    public DecisaoMediacao decisao() { return decisao; }
    public String motivoDecisao() { return motivoDecisao; }
    public UUID decisaoId() { return decisaoId; }
    public int tentativasEntrega() { return tentativasEntrega; }
    public String ultimoErroEntrega() { return ultimoErroEntrega; }
    public OffsetDateTime atualizadaEm() { return atualizadaEm; }
    public UUID canceladaPor() { return canceladaPor; }
    public OffsetDateTime canceladaEm() { return canceladaEm; }

    private static boolean estaVazio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static String motivoDecisaoValido(DecisaoMediacao escolhida, String motivo) {
        var normalizado = motivo == null ? "" : motivo.strip();
        if (escolhida == DecisaoMediacao.CANCELAR_REEMBOLSAR && (normalizado.length() < TAMANHO_MINIMO_MOTIVO_DECISAO
                || normalizado.length() > TAMANHO_MAXIMO_MOTIVO_DECISAO)) {
            throw new RequisicaoInvalidaException("Para cancelar o pedido e reembolsar, explique o motivo da decisão com "
                    + TAMANHO_MINIMO_MOTIVO_DECISAO + " a " + TAMANHO_MAXIMO_MOTIVO_DECISAO + " caracteres.");
        }
        if (normalizado.length() > TAMANHO_MAXIMO_MOTIVO_DECISAO) {
            throw new RequisicaoInvalidaException("O motivo da decisão deve ter até " + TAMANHO_MAXIMO_MOTIVO_DECISAO
                    + " caracteres.");
        }
        if (contemCaractereDeControle(normalizado)) {
            throw new RequisicaoInvalidaException("O motivo da decisão contém caracteres não permitidos. Revise o texto "
                    + "e tente novamente.");
        }
        return normalizado.isEmpty() ? null : normalizado;
    }

    private static boolean contemCaractereDeControle(String texto) {
        return texto.codePoints().anyMatch(caractere -> Character.isISOControl(caractere) && caractere != '\n'
                && caractere != '\r' && caractere != '\t');
    }

    public record Dados(UUID id, UUID pedidoId, UUID compradorId, UUID artesaoId, String assunto, String relato,
            EstadoMediacao estado, DecisaoMediacao decisao, String motivoDecisao, UUID decisaoId,
            int tentativasEntrega, String ultimoErroEntrega, OffsetDateTime criadaEm, OffsetDateTime atualizadaEm,
            UUID canceladaPor, OffsetDateTime canceladaEm) {
    }
}
