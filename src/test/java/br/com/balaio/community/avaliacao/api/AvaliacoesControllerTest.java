package br.com.balaio.community.avaliacao.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.balaio.community.avaliacao.application.AvaliacaoService;
import br.com.balaio.community.avaliacao.application.AvaliacoesPublicas;
import br.com.balaio.community.avaliacao.domain.Avaliacao;
import br.com.balaio.community.avaliacao.domain.ContagemAspecto;
import br.com.balaio.community.avaliacao.domain.Reputacao;
import br.com.balaio.community.avaliacao.domain.ResumoAvaliacoes;
import br.com.balaio.community.shared.paginacao.Pagina;
import br.com.balaio.community.shared.config.WebConfig;
import br.com.balaio.community.shared.security.SecurityConfig;
import br.com.balaio.community.shared.security.UsuarioAutenticadoArgumentResolver;

@WebMvcTest(AvaliacoesController.class)
@Import({ SecurityConfig.class, WebConfig.class, UsuarioAutenticadoArgumentResolver.class })
class AvaliacoesControllerTest {
    private final UUID pedido = UUID.randomUUID();

    @Autowired MockMvc mvc;
    @MockitoBean AvaliacaoService avaliacoes;
    @MockitoBean JwtDecoder decoder;

    @Test
    void avaliarExigeLogin() throws Exception {
        mvc.perform(post("/api/v1/pedidos/" + pedido + "/avaliacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nota\":5}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void avaliacaoCriadaRetorna201ComAspectos() throws Exception {
        var avaliacao = new Avaliacao(UUID.randomUUID(), pedido, UUID.randomUUID(), UUID.randomUUID(), "vaso", 5,
                "Ótima", List.of("Prazo"), OffsetDateTime.of(2026, 11, 14, 12, 0, 0, 0, ZoneOffset.UTC), "Maria S.");
        when(avaliacoes.avaliar(eq(pedido), any(), any())).thenReturn(avaliacao);

        mvc.perform(post("/api/v1/pedidos/" + pedido + "/avaliacao")
                        .with(jwt().jwt(t -> t.subject(UUID.randomUUID().toString()).claim("papel", "comprador")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nota\":5,\"comentario\":\"Ótima\",\"aspectos\":[\"Prazo\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dados.nota").value(5))
                .andExpect(jsonPath("$.dados.aspectos[0]").value("Prazo"));
    }

    @Test
    void reputacaoEhPublica() throws Exception {
        when(avaliacoes.reputacaoDoArtesao("artesao-1")).thenReturn(Reputacao.das(List.of(4, 5)));

        mvc.perform(get("/api/v1/artesaos/artesao-1/reputacao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.media").value(4.5))
                .andExpect(jsonPath("$.dados.total").value(2))
                .andExpect(jsonPath("$.dados.distribuicao['5']").value(1));
    }

    @Test
    void avaliacoesDaPecaSaoPublicasSemDadosDoCompradorOuPedido() throws Exception {
        var avaliacao = new Avaliacao(UUID.randomUUID(), pedido, UUID.randomUUID(), UUID.randomUUID(), "vaso", 5,
                "Linda", List.of("Fiel às fotos"), OffsetDateTime.of(2026, 11, 14, 12, 0, 0, 0, ZoneOffset.UTC),
                "Maria S.");
        var resumo = ResumoAvaliacoes.das(List.of(5, 5, 4), List.of(new ContagemAspecto("Fiel às fotos", 2)));
        when(avaliacoes.listarDaPeca(eq("vaso"), eq(Pagina.de(0, AvaliacoesController.TAMANHO_PADRAO_LISTAGEM))))
                .thenReturn(new AvaliacoesPublicas(resumo, List.of(avaliacao), Pagina.de(0, 5)));

        mvc.perform(get("/api/v1/pecas/vaso/avaliacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.resumo.media").value(4.7))
                .andExpect(jsonPath("$.dados.resumo.total").value(3))
                .andExpect(jsonPath("$.dados.resumo.distribuicao[0].estrelas").value(5))
                .andExpect(jsonPath("$.dados.resumo.distribuicao[0].quantidade").value(2))
                .andExpect(jsonPath("$.dados.resumo.aspectos[0].aspecto").value("Fiel às fotos"))
                .andExpect(jsonPath("$.dados.avaliacoes[0].autor").value("Maria S."))
                .andExpect(jsonPath("$.dados.avaliacoes[0].aspectos[0]").value("Fiel às fotos"))
                .andExpect(jsonPath("$.dados.avaliacoes[0]", not(hasKey("pedidoId"))))
                .andExpect(jsonPath("$.dados.avaliacoes[0]", not(hasKey("compradorId"))))
                .andExpect(jsonPath("$.dados.avaliacoes[0]", not(hasKey("artesaoId"))))
                .andExpect(jsonPath("$.dados.temMais").value(true));
    }

    @Test
    void avaliacaoSemNomeGuardadoApareceComoComprador() throws Exception {
        var antiga = new Avaliacao(UUID.randomUUID(), pedido, UUID.randomUUID(), UUID.randomUUID(), "vaso", 4, null,
                List.of(), OffsetDateTime.of(2026, 11, 1, 12, 0, 0, 0, ZoneOffset.UTC), null);
        when(avaliacoes.listarDoArtesao(eq("artesao-1"), eq(Pagina.de(1, 1))))
                .thenReturn(new AvaliacoesPublicas(ResumoAvaliacoes.das(List.of(4, 5, 3), List.of()),
                        List.of(antiga), Pagina.de(1, 1)));

        mvc.perform(get("/api/v1/artesaos/artesao-1/avaliacoes").param("pagina", "1").param("tamanho", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dados.avaliacoes[0].autor").value("Comprador"))
                .andExpect(jsonPath("$.dados.pagina").value(1))
                .andExpect(jsonPath("$.dados.temMais").value(true));
    }

    @Test
    void tamanhoDePaginaInvalidoRetorna400() throws Exception {
        mvc.perform(get("/api/v1/pecas/vaso/avaliacoes").param("tamanho", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rotaSemRegraExplicitaExigeAutenticacao() throws Exception {
        mvc.perform(get("/api/v1/rota-sem-regra"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro.codigo").value("NAO_AUTENTICADO"));
    }
}
