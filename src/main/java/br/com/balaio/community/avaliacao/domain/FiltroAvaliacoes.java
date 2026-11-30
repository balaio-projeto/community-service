package br.com.balaio.community.avaliacao.domain;

import java.util.UUID;

public sealed interface FiltroAvaliacoes {
    record DaPeca(String pecaSlug) implements FiltroAvaliacoes {
    }

    record DoArtesao(UUID artesaoId) implements FiltroAvaliacoes {
    }
}
