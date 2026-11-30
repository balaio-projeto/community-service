package br.com.balaio.community.avaliacao.application;

import java.util.List;

import br.com.balaio.community.avaliacao.domain.Avaliacao;
import br.com.balaio.community.avaliacao.domain.ResumoAvaliacoes;
import br.com.balaio.community.shared.paginacao.Pagina;

public record AvaliacoesPublicas(ResumoAvaliacoes resumo, List<Avaliacao> avaliacoes, Pagina pagina) {
    public AvaliacoesPublicas {
        avaliacoes = List.copyOf(avaliacoes);
    }

    public boolean temMais() {
        return pagina.deslocamento() + avaliacoes.size() < resumo.total();
    }
}
