package br.com.balaio.community.avaliacao.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.com.balaio.community.avaliacao.application.AvaliacaoService.NovaAvaliacao;
import br.com.balaio.community.avaliacao.application.port.out.AvaliacoesPort;
import br.com.balaio.community.avaliacao.application.port.out.PedidosAvaliaveisPort;
import br.com.balaio.community.avaliacao.domain.Avaliacao;
import br.com.balaio.community.avaliacao.domain.ContagemAspecto;
import br.com.balaio.community.avaliacao.domain.FiltroAvaliacoes;
import br.com.balaio.community.avaliacao.domain.PedidoAvaliavel;
import br.com.balaio.community.avaliacao.domain.ResumoAvaliacoes.FaixaDeNota;
import br.com.balaio.community.shared.exception.AcessoNegadoException;
import br.com.balaio.community.shared.exception.ConflitoException;
import br.com.balaio.community.shared.exception.RecursoNaoEncontradoException;
import br.com.balaio.community.shared.exception.ServicoIndisponivelException;
import br.com.balaio.community.shared.paginacao.Pagina;
import br.com.balaio.community.shared.security.Papel;
import br.com.balaio.community.shared.security.UsuarioAutenticado;
import br.com.balaio.community.shared.servicos.PerfilPort;

class AvaliacaoServiceTest {
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-14T12:00:00Z"), ZoneOffset.UTC);
    private static final NovaAvaliacao CINCO_ESTRELAS = new NovaAvaliacao(5, "Ótima", List.of("Prazo"));

    private final UUID pedidoId = UUID.randomUUID();
    private final UUID artesaoId = UUID.randomUUID();
    private final UsuarioAutenticado comprador = new UsuarioAutenticado(UUID.randomUUID(), Papel.COMPRADOR, "t");

    private PedidosAvaliaveisPort pedidos;
    private PerfilPort perfis;
    private AvaliacoesEmMemoria armazenamento;
    private AvaliacaoService avaliacoes;

    @BeforeEach
    void preparar() {
        pedidos = mock(PedidosAvaliaveisPort.class);
        perfis = mock(PerfilPort.class);
        armazenamento = new AvaliacoesEmMemoria();
        avaliacoes = new AvaliacaoService(armazenamento, pedidos, perfis, RELOGIO);
        when(perfis.nomeDoUsuario("t")).thenReturn("Maria da Silva");
        when(pedidos.buscarDoComprador(pedidoId, "t"))
                .thenReturn(new PedidoAvaliavel(pedidoId, comprador.id(), artesaoId, "vaso", "entregue"));
    }

    @Test
    void compradorAvaliaPedidoEntregueEReputacaoReflete() {
        avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, comprador);

        var reputacao = avaliacoes.reputacaoDoArtesao("artesao-" + artesaoId);
        assertThat(reputacao.total()).isEqualTo(1);
        assertThat(avaliacoes.consultarDoPedido(pedidoId, comprador).nota()).isEqualTo(5);
    }

    @Test
    void segundaAvaliacaoDoMesmoPedidoEhRecusada() {
        avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, comprador);

        assertThatThrownBy(() -> avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, comprador))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void artesaoVendedorNaoAvaliaOPedidoQueVendeu() {
        var artesao = new UsuarioAutenticado(artesaoId, Papel.ARTESAO, "t");

        assertThatThrownBy(() -> avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, artesao))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(avaliacoes.reputacaoDoArtesao("artesao-" + artesaoId).total()).isZero();
    }

    @Test
    void artesaoAvaliaACompraQueFezDeOutroAtelie() {
        var artesaoComprador = new UsuarioAutenticado(UUID.randomUUID(), Papel.ARTESAO, "token-artesao");
        UUID compra = UUID.randomUUID();
        when(pedidos.buscarDoComprador(compra, "token-artesao"))
                .thenReturn(new PedidoAvaliavel(compra, artesaoComprador.id(), artesaoId, "cesto", "entregue"));

        avaliacoes.avaliar(compra, CINCO_ESTRELAS, artesaoComprador);

        assertThat(avaliacoes.consultarDoPedido(compra, artesaoComprador).nota()).isEqualTo(5);
        assertThat(avaliacoes.reputacaoDoArtesao("artesao-" + artesaoId).total()).isEqualTo(1);
    }

    @Test
    void organizadorEAdminNaoAvaliamPedido() {
        for (var papel : List.of(Papel.ORGANIZADOR, Papel.ADMIN)) {
            var usuario = new UsuarioAutenticado(UUID.randomUUID(), papel, "t");

            assertThatThrownBy(() -> avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, usuario))
                    .isInstanceOf(AcessoNegadoException.class);
        }
        verifyNoInteractions(pedidos);
    }

    @Test
    void outroCompradorNaoVeAvaliacaoAlheia() {
        avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, comprador);
        var outro = new UsuarioAutenticado(UUID.randomUUID(), Papel.COMPRADOR, "x");

        assertThatThrownBy(() -> avaliacoes.consultarDoPedido(pedidoId, outro))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void slugDeArtesaoInvalidoRetornaNaoEncontrado() {
        assertThatThrownBy(() -> avaliacoes.reputacaoDoArtesao("maria"))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void avaliacaoGuardaSomenteNomeReduzidoDoAutor() {
        avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, comprador);

        assertThat(avaliacoes.consultarDoPedido(pedidoId, comprador).autorExibicao()).isEqualTo("Maria S.");
    }

    @Test
    void perfilIndisponivelNaoImpedeAAvaliacao() {
        when(perfis.nomeDoUsuario("t")).thenThrow(new ServicoIndisponivelException("PERFIL_INDISPONIVEL", "x"));

        avaliacoes.avaliar(pedidoId, CINCO_ESTRELAS, comprador);

        assertThat(avaliacoes.consultarDoPedido(pedidoId, comprador).autorExibicao()).isNull();
    }

    @Test
    void listagemDaPecaTrazResumoAspectosEPaginaMaisRecentePrimeiro() {
        armazenar("vaso", 5, List.of("Fiel às fotos", "Embalagem caprichada"), 1);
        armazenar("vaso", 4, List.of("Fiel às fotos"), 2);
        armazenar("vaso", 5, List.of(), 3);
        armazenar("cesto", 1, List.of("Atraso"), 4);

        var primeira = avaliacoes.listarDaPeca("vaso", Pagina.de(0, 2));

        assertThat(primeira.resumo().total()).isEqualTo(3);
        assertThat(primeira.resumo().media()).isEqualByComparingTo("4.7");
        assertThat(primeira.resumo().distribuicao()).containsExactly(new FaixaDeNota(5, 2), new FaixaDeNota(4, 1),
                new FaixaDeNota(3, 0), new FaixaDeNota(2, 0), new FaixaDeNota(1, 0));
        assertThat(primeira.resumo().aspectos()).containsExactly(new ContagemAspecto("Fiel às fotos", 2),
                new ContagemAspecto("Embalagem caprichada", 1));
        assertThat(primeira.avaliacoes()).extracting(Avaliacao::criadaEm)
                .containsExactly(diaDeNovembro(3), diaDeNovembro(2));
        assertThat(primeira.temMais()).isTrue();
        assertThat(avaliacoes.listarDaPeca("vaso", Pagina.de(1, 2)).temMais()).isFalse();
    }

    @Test
    void pecaSemAvaliacoesRetornaResumoVazioSemConsultarAspectos() {
        var vazia = avaliacoes.listarDaPeca("sem-avaliacao", Pagina.de(0, 5));

        assertThat(vazia.resumo().total()).isZero();
        assertThat(vazia.resumo().media()).isNull();
        assertThat(vazia.resumo().distribuicao()).hasSize(5).allMatch(faixa -> faixa.quantidade() == 0);
        assertThat(vazia.avaliacoes()).isEmpty();
        assertThat(vazia.temMais()).isFalse();
        assertThat(armazenamento.consultasDeAspectos).isZero();
    }

    @Test
    void listagemDoArtesaoFiltraPeloSlugEValidaFormato() {
        armazenar("vaso", 5, List.of(), 1);
        armazenar("cesto", 3, List.of(), 2);

        assertThat(avaliacoes.listarDoArtesao("artesao-" + artesaoId, Pagina.de(0, 5)).resumo().total())
                .isEqualTo(2);
        assertThatThrownBy(() -> avaliacoes.listarDoArtesao("maria", Pagina.de(0, 5)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    private void armazenar(String pecaSlug, int nota, List<String> aspectos, int dia) {
        armazenamento.registrar(new Avaliacao(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), artesaoId,
                pecaSlug, nota, null, aspectos, diaDeNovembro(dia), "Ana P."));
    }

    private static OffsetDateTime diaDeNovembro(int dia) {
        return OffsetDateTime.of(2026, 11, dia, 12, 0, 0, 0, ZoneOffset.UTC);
    }

    private static final class AvaliacoesEmMemoria implements AvaliacoesPort {
        private final List<Avaliacao> armazenadas = new ArrayList<>();
        private int consultasDeAspectos;

        @Override
        public boolean existeParaPedido(UUID pedidoId) {
            return buscarDoPedido(pedidoId).isPresent();
        }

        @Override
        public Avaliacao registrar(Avaliacao avaliacao) {
            armazenadas.add(avaliacao);
            return avaliacao;
        }

        @Override
        public Optional<Avaliacao> buscarDoPedido(UUID pedidoId) {
            return armazenadas.stream().filter(a -> a.pedidoId().equals(pedidoId)).findFirst();
        }

        @Override
        public List<Integer> notasDoArtesao(UUID artesaoId) {
            return armazenadas.stream().filter(a -> a.artesaoId().equals(artesaoId)).map(Avaliacao::nota).toList();
        }

        @Override
        public List<Avaliacao> listar(FiltroAvaliacoes filtro, Pagina pagina) {
            return armazenadas.stream().filter(criterio(filtro))
                    .sorted(Comparator.comparing(Avaliacao::criadaEm).reversed())
                    .skip(pagina.deslocamento()).limit(pagina.tamanho()).toList();
        }

        @Override
        public List<Integer> notas(FiltroAvaliacoes filtro) {
            return armazenadas.stream().filter(criterio(filtro)).map(Avaliacao::nota).toList();
        }

        @Override
        public List<ContagemAspecto> aspectosMaisCitados(FiltroAvaliacoes filtro, int limite) {
            consultasDeAspectos++;
            Map<String, Long> contagem = armazenadas.stream().filter(criterio(filtro))
                    .flatMap(avaliacao -> avaliacao.aspectos().stream())
                    .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
            return contagem.entrySet().stream()
                    .map(entrada -> new ContagemAspecto(entrada.getKey(), entrada.getValue()))
                    .sorted(Comparator.comparing(ContagemAspecto::quantidade).reversed()
                            .thenComparing(ContagemAspecto::aspecto))
                    .limit(limite).toList();
        }

        private static Predicate<Avaliacao> criterio(FiltroAvaliacoes filtro) {
            return switch (filtro) {
                case FiltroAvaliacoes.DaPeca(String pecaSlug) -> avaliacao -> avaliacao.pecaSlug().equals(pecaSlug);
                case FiltroAvaliacoes.DoArtesao(UUID artesao) -> avaliacao -> avaliacao.artesaoId().equals(artesao);
            };
        }
    }
}
