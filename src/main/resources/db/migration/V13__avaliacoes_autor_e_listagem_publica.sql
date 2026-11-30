ALTER TABLE avaliacoes ADD COLUMN autor_exibicao VARCHAR(60);

CREATE INDEX idx_avaliacoes_peca_recentes ON avaliacoes(peca_slug, criada_em DESC, id DESC);
CREATE INDEX idx_avaliacoes_artesao_recentes ON avaliacoes(artesao_id, criada_em DESC, id DESC);
