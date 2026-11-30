package br.com.balaio.community.avaliacao.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;

public record ResumoAvaliacoes(BigDecimal media, int total, List<FaixaDeNota> distribuicao,
        List<ContagemAspecto> aspectos) {

    public ResumoAvaliacoes {
        distribuicao = List.copyOf(distribuicao);
        aspectos = List.copyOf(aspectos);
    }

    public static ResumoAvaliacoes das(List<Integer> notas, List<ContagemAspecto> aspectos) {
        var reputacao = Reputacao.das(notas);
        var distribuicao = IntStream.iterate(Avaliacao.NOTA_MAXIMA, nota -> nota >= Avaliacao.NOTA_MINIMA, nota -> nota - 1)
                .mapToObj(nota -> new FaixaDeNota(nota, reputacao.distribuicao().get(nota)))
                .toList();
        return new ResumoAvaliacoes(reputacao.media(), reputacao.total(), distribuicao, aspectos);
    }

    public record FaixaDeNota(int estrelas, long quantidade) {
    }
}
