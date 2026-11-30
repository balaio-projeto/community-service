package br.com.balaio.community.avaliacao.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import br.com.balaio.community.avaliacao.application.AvaliacoesPublicas;
import br.com.balaio.community.avaliacao.domain.Avaliacao;
import br.com.balaio.community.avaliacao.domain.NomeDeExibicao;
import br.com.balaio.community.avaliacao.domain.ResumoAvaliacoes;

public record AvaliacoesPublicasResponse(ResumoAvaliacoes resumo, List<AvaliacaoPublica> avaliacoes, int pagina,
        int tamanho, boolean temMais) {

    static AvaliacoesPublicasResponse de(AvaliacoesPublicas publicas) {
        return new AvaliacoesPublicasResponse(publicas.resumo(),
                publicas.avaliacoes().stream().map(AvaliacaoPublica::de).toList(), publicas.pagina().numero(),
                publicas.pagina().tamanho(), publicas.temMais());
    }

    public record AvaliacaoPublica(UUID id, int nota, String comentario, List<String> aspectos, String autor,
            OffsetDateTime criadaEm) {
        static AvaliacaoPublica de(Avaliacao avaliacao) {
            return new AvaliacaoPublica(avaliacao.id(), avaliacao.nota(), avaliacao.comentario(), avaliacao.aspectos(),
                    NomeDeExibicao.paraExibir(avaliacao.autorExibicao()), avaliacao.criadaEm());
        }
    }
}
