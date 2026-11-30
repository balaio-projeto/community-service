package br.com.balaio.community.avaliacao.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import br.com.balaio.community.avaliacao.application.port.out.AvaliacoesPort;
import br.com.balaio.community.avaliacao.domain.Avaliacao;
import br.com.balaio.community.avaliacao.domain.ContagemAspecto;
import br.com.balaio.community.avaliacao.domain.FiltroAvaliacoes;
import br.com.balaio.community.avaliacao.domain.FiltroAvaliacoes.DaPeca;
import br.com.balaio.community.avaliacao.domain.FiltroAvaliacoes.DoArtesao;
import br.com.balaio.community.shared.paginacao.Pagina;

@Component
class AvaliacoesPersistenceAdapter implements AvaliacoesPort {
    private final SpringDataAvaliacaoRepository repositorio;

    AvaliacoesPersistenceAdapter(SpringDataAvaliacaoRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public boolean existeParaPedido(UUID pedidoId) {
        return repositorio.existsByPedidoId(pedidoId);
    }

    @Override
    public Avaliacao registrar(Avaliacao avaliacao) {
        try {
            return repositorio.saveAndFlush(AvaliacaoJpaEntity.de(avaliacao)).paraDominio();
        } catch (DataIntegrityViolationException avaliacaoSimultanea) {
            throw Avaliacao.pedidoNaoAvaliavel();
        }
    }

    @Override
    public Optional<Avaliacao> buscarDoPedido(UUID pedidoId) {
        return repositorio.findByPedidoId(pedidoId).map(AvaliacaoJpaEntity::paraDominio);
    }

    @Override
    public List<Integer> notasDoArtesao(UUID artesaoId) {
        return repositorio.notasDoArtesao(artesaoId);
    }

    @Override
    public List<Avaliacao> listar(FiltroAvaliacoes filtro, Pagina pagina) {
        var paginacao = PageRequest.of(pagina.numero(), pagina.tamanho());
        var encontradas = switch (filtro) {
            case DaPeca(String pecaSlug) -> repositorio.findByPecaSlugOrderByCriadaEmDescIdDesc(pecaSlug, paginacao);
            case DoArtesao(UUID artesaoId) -> repositorio.findByArtesaoIdOrderByCriadaEmDescIdDesc(artesaoId, paginacao);
        };
        return encontradas.stream().map(AvaliacaoJpaEntity::paraDominio).toList();
    }

    @Override
    public List<Integer> notas(FiltroAvaliacoes filtro) {
        return switch (filtro) {
            case DaPeca(String pecaSlug) -> repositorio.notasDaPeca(pecaSlug);
            case DoArtesao(UUID artesaoId) -> repositorio.notasDoArtesao(artesaoId);
        };
    }

    @Override
    public List<ContagemAspecto> aspectosMaisCitados(FiltroAvaliacoes filtro, int limite) {
        var primeiros = PageRequest.of(0, limite);
        return switch (filtro) {
            case DaPeca(String pecaSlug) -> repositorio.aspectosDaPeca(pecaSlug, primeiros);
            case DoArtesao(UUID artesaoId) -> repositorio.aspectosDoArtesao(artesaoId, primeiros);
        };
    }
}
