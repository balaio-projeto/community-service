package br.com.balaio.community.avaliacao.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.balaio.community.avaliacao.domain.ContagemAspecto;

interface SpringDataAvaliacaoRepository extends JpaRepository<AvaliacaoJpaEntity, UUID> {
    boolean existsByPedidoId(UUID pedidoId);

    Optional<AvaliacaoJpaEntity> findByPedidoId(UUID pedidoId);

    @Query("select cast(a.nota as Integer) from AvaliacaoJpaEntity a where a.artesaoId = :artesaoId")
    List<Integer> notasDoArtesao(@Param("artesaoId") UUID artesaoId);

    @Query("select cast(a.nota as Integer) from AvaliacaoJpaEntity a where a.pecaSlug = :pecaSlug")
    List<Integer> notasDaPeca(@Param("pecaSlug") String pecaSlug);

    List<AvaliacaoJpaEntity> findByPecaSlugOrderByCriadaEmDescIdDesc(String pecaSlug, Pageable pagina);

    List<AvaliacaoJpaEntity> findByArtesaoIdOrderByCriadaEmDescIdDesc(UUID artesaoId, Pageable pagina);

    @Query("""
            select new br.com.balaio.community.avaliacao.domain.ContagemAspecto(aspecto, count(a))
            from AvaliacaoJpaEntity a join a.aspectos aspecto
            where a.pecaSlug = :pecaSlug
            group by aspecto
            order by count(a) desc, aspecto asc""")
    List<ContagemAspecto> aspectosDaPeca(@Param("pecaSlug") String pecaSlug, Pageable limite);

    @Query("""
            select new br.com.balaio.community.avaliacao.domain.ContagemAspecto(aspecto, count(a))
            from AvaliacaoJpaEntity a join a.aspectos aspecto
            where a.artesaoId = :artesaoId
            group by aspecto
            order by count(a) desc, aspecto asc""")
    List<ContagemAspecto> aspectosDoArtesao(@Param("artesaoId") UUID artesaoId, Pageable limite);
}
