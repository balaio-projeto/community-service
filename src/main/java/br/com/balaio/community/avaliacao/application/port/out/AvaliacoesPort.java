package br.com.balaio.community.avaliacao.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.balaio.community.avaliacao.domain.Avaliacao;
import br.com.balaio.community.avaliacao.domain.ContagemAspecto;
import br.com.balaio.community.avaliacao.domain.FiltroAvaliacoes;
import br.com.balaio.community.shared.paginacao.Pagina;

public interface AvaliacoesPort {
    boolean existeParaPedido(UUID pedidoId);

    Avaliacao registrar(Avaliacao avaliacao);

    Optional<Avaliacao> buscarDoPedido(UUID pedidoId);

    List<Integer> notasDoArtesao(UUID artesaoId);

    List<Avaliacao> listar(FiltroAvaliacoes filtro, Pagina pagina);

    List<Integer> notas(FiltroAvaliacoes filtro);

    List<ContagemAspecto> aspectosMaisCitados(FiltroAvaliacoes filtro, int limite);
}
