package br.com.balaio.community.avaliacao.application;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.balaio.community.avaliacao.application.port.out.AvaliacoesPort;
import br.com.balaio.community.avaliacao.application.port.out.PedidosAvaliaveisPort;
import br.com.balaio.community.avaliacao.domain.Avaliacao;
import br.com.balaio.community.avaliacao.domain.FiltroAvaliacoes;
import br.com.balaio.community.avaliacao.domain.Reputacao;
import br.com.balaio.community.avaliacao.domain.ResumoAvaliacoes;
import br.com.balaio.community.shared.exception.RecursoNaoEncontradoException;
import br.com.balaio.community.shared.exception.ServicoIndisponivelException;
import br.com.balaio.community.shared.paginacao.Pagina;
import br.com.balaio.community.shared.security.UsuarioAutenticado;
import br.com.balaio.community.shared.servicos.PerfilPort;

@Service
public class AvaliacaoService {
    static final int LIMITE_ASPECTOS_NO_RESUMO = 6;

    private final AvaliacoesPort avaliacoes;
    private final PedidosAvaliaveisPort pedidos;
    private final PerfilPort perfis;
    private final Clock relogio;

    public AvaliacaoService(AvaliacoesPort avaliacoes, PedidosAvaliaveisPort pedidos, PerfilPort perfis,
            Clock relogio) {
        this.avaliacoes = avaliacoes;
        this.pedidos = pedidos;
        this.perfis = perfis;
        this.relogio = relogio;
    }

    public Avaliacao avaliar(UUID pedidoId, NovaAvaliacao nova, UsuarioAutenticado comprador) {
        comprador.exigirQuemCompra();
        if (avaliacoes.existeParaPedido(pedidoId)) {
            throw Avaliacao.pedidoNaoAvaliavel();
        }
        var pedido = pedidos.buscarDoComprador(pedidoId, comprador.token());
        if (!pedido.compradorId().equals(comprador.id())) {
            throw avaliacaoNaoEncontrada();
        }
        var avaliacao = Avaliacao.registrar(pedido, nova.nota(), nova.comentario(), nova.aspectos(),
                OffsetDateTime.now(relogio));
        return avaliacoes.registrar(avaliacao.assinadaPor(nomeDe(comprador)));
    }

    @Transactional(readOnly = true)
    public Avaliacao consultarDoPedido(UUID pedidoId, UsuarioAutenticado comprador) {
        return avaliacoes.buscarDoPedido(pedidoId)
                .filter(avaliacao -> avaliacao.compradorId().equals(comprador.id()))
                .orElseThrow(AvaliacaoService::avaliacaoNaoEncontrada);
    }

    @Transactional(readOnly = true)
    public Reputacao reputacaoDoArtesao(String artesaoSlug) {
        return Reputacao.das(avaliacoes.notasDoArtesao(idDoSlug(artesaoSlug)));
    }

    @Transactional(readOnly = true)
    public AvaliacoesPublicas listarDaPeca(String pecaSlug, Pagina pagina) {
        return listar(new FiltroAvaliacoes.DaPeca(pecaSlug), pagina);
    }

    @Transactional(readOnly = true)
    public AvaliacoesPublicas listarDoArtesao(String artesaoSlug, Pagina pagina) {
        return listar(new FiltroAvaliacoes.DoArtesao(idDoSlug(artesaoSlug)), pagina);
    }

    private AvaliacoesPublicas listar(FiltroAvaliacoes filtro, Pagina pagina) {
        var notas = avaliacoes.notas(filtro);
        if (notas.isEmpty()) {
            return new AvaliacoesPublicas(ResumoAvaliacoes.das(notas, List.of()), List.of(), pagina);
        }
        var resumo = ResumoAvaliacoes.das(notas, avaliacoes.aspectosMaisCitados(filtro, LIMITE_ASPECTOS_NO_RESUMO));
        return new AvaliacoesPublicas(resumo, avaliacoes.listar(filtro, pagina), pagina);
    }

    private String nomeDe(UsuarioAutenticado comprador) {
        try {
            return perfis.nomeDoUsuario(comprador.token());
        } catch (ServicoIndisponivelException perfilIndisponivel) {
            return null;
        }
    }

    private static UUID idDoSlug(String artesaoSlug) {
        if (artesaoSlug == null || !artesaoSlug.startsWith(UsuarioAutenticado.PREFIXO_SLUG_ARTESAO)) {
            throw artesaoNaoEncontrado();
        }
        try {
            return UUID.fromString(artesaoSlug.substring(UsuarioAutenticado.PREFIXO_SLUG_ARTESAO.length()));
        } catch (IllegalArgumentException invalido) {
            throw artesaoNaoEncontrado();
        }
    }

    private static RecursoNaoEncontradoException avaliacaoNaoEncontrada() {
        return new RecursoNaoEncontradoException("AVALIACAO_NAO_ENCONTRADA", "Não encontramos esta avaliação.");
    }

    private static RecursoNaoEncontradoException artesaoNaoEncontrado() {
        return new RecursoNaoEncontradoException("ARTESAO_NAO_ENCONTRADO", "Não encontramos este artesão.");
    }

    public record NovaAvaliacao(Integer nota, String comentario, List<String> aspectos) {
    }
}
