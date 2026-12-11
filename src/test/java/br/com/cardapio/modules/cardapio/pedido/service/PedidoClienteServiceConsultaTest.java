package br.com.cardapio.modules.cardapio.pedido.service;

import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.infrastructure.exception.BusinessExceptionMessage;
import br.com.cardapio.infrastructure.push.WebPushClient;
import br.com.cardapio.infrastructure.service.TokenService;
import br.com.cardapio.modules.cardapio.adicional.model.Adicional;
import br.com.cardapio.modules.cardapio.adicional.repository.IAdicionalRepository;
import br.com.cardapio.modules.cardapio.cliente.model.Cliente;
import br.com.cardapio.modules.cardapio.cliente.repository.IClienteRepository;
import br.com.cardapio.modules.cardapio.itemcardapio.model.Especificacao;
import br.com.cardapio.modules.cardapio.itemcardapio.model.ItemCardapio;
import br.com.cardapio.modules.cardapio.itemcardapio.repository.IItemCardapioRepository;
import br.com.cardapio.modules.cardapio.pedido.dto.request.ConsultaPedidosRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.InscricaoPushRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoItemRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoCriadoResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.enums.FormaPagamento;
import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import br.com.cardapio.modules.cardapio.pedido.model.Pedido;
import br.com.cardapio.modules.cardapio.pedido.model.PedidoInscricaoPush;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoInscricaoPushRepository;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoRepository;
import br.com.cardapio.modules.core.restaurante.model.Restaurante;
import br.com.cardapio.modules.core.restaurante.repository.IRestauranteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoClienteServiceConsultaTest {

    private static final String SLUG = "cafe-do-ze";
    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc";

    private final UUID restauranteId = UUID.randomUUID();

    @Mock
    private IPedidoRepository pedidoRepository;
    @Mock
    private IPedidoInscricaoPushRepository inscricaoPushRepository;
    @Mock
    private IRestauranteRepository restauranteRepository;
    @Mock
    private IItemCardapioRepository itemCardapioRepository;
    @Mock
    private IAdicionalRepository adicionalRepository;
    @Mock
    private IClienteRepository clienteRepository;
    @Mock
    private TokenService tokenService;
    @Mock
    private WebPushClient webPushClient;

    @InjectMocks
    private PedidoClienteService pedidoClienteService;

    private Restaurante restaurante;

    @BeforeEach
    void setUp() {
        restaurante = Mockito.spy(new Restaurante());
        Mockito.lenient().when(restaurante.getId()).thenReturn(restauranteId);
        restaurante.setNome("Café do Zé");
        restaurante.setSlug(SLUG);
    }

    private void restauranteAtivo() {
        when(restauranteRepository.findBySlugAndAtivoTrue(SLUG)).thenReturn(Optional.of(restaurante));
    }

    @Test
    @DisplayName("Inscrição com endpoint fora dos serviços de push é recusada")
    void saveInscricaoPush_HostForaDaLista_LancaInscricaoPushInvalida() {
        restauranteAtivo();

        assertErro(() -> pedidoClienteService.saveInscricaoPush(SLUG,
                new InscricaoPushRequestDTO(List.of("t"), "https://interno.local/x", chaveP256dh(), segredoAuth())),
                BusinessExceptionMessage.INSCRICAO_PUSH_INVALIDA);
        verify(inscricaoPushRepository, never()).save(any());
    }

    @Test
    @DisplayName("Inscrição com chaves de tamanho errado é recusada")
    void saveInscricaoPush_ChavesInvalidas_LancaInscricaoPushInvalida() {
        restauranteAtivo();

        assertErro(() -> pedidoClienteService.saveInscricaoPush(SLUG,
                new InscricaoPushRequestDTO(List.of("t"), ENDPOINT, "AAAA", segredoAuth())),
                BusinessExceptionMessage.INSCRICAO_PUSH_INVALIDA);
        assertErro(() -> pedidoClienteService.saveInscricaoPush(SLUG,
                new InscricaoPushRequestDTO(List.of("t"), ENDPOINT, chaveP256dh(), "AAAA")),
                BusinessExceptionMessage.INSCRICAO_PUSH_INVALIDA);
    }

    @Test
    @DisplayName("Inscrição grava por upsert, atualiza a existente e respeita o limite de navegadores por pedido")
    void saveInscricaoPush_PedidosDosTokens_GravaAtualizaEIgnoraCheio() {
        restauranteAtivo();
        final Pedido novo = pedidoComId();
        final Pedido existente = pedidoComId();
        final Pedido cheio = pedidoComId();
        final UUID idNovo = novo.getId();
        final UUID idExistente = existente.getId();
        final UUID idCheio = cheio.getId();
        when(tokenService.validateTokenPedido("a")).thenReturn(idNovo);
        when(tokenService.validateTokenPedido("b")).thenReturn(idExistente);
        when(tokenService.validateTokenPedido("c")).thenReturn(idCheio);
        when(pedidoRepository.findByIdInAndRestauranteIdOrderByCriadoEmDesc(anyCollection(), any())).thenReturn(List.of(novo, existente, cheio));
        when(inscricaoPushRepository.findByPedidoIdAndEndpoint(idNovo, ENDPOINT)).thenReturn(Optional.empty());
        when(inscricaoPushRepository.findByPedidoIdAndEndpoint(idExistente, ENDPOINT)).thenReturn(Optional.of(new PedidoInscricaoPush()));
        when(inscricaoPushRepository.findByPedidoIdAndEndpoint(idCheio, ENDPOINT)).thenReturn(Optional.empty());
        when(inscricaoPushRepository.countByPedidoId(idNovo)).thenReturn(0L);
        when(inscricaoPushRepository.countByPedidoId(idCheio)).thenReturn(5L);

        pedidoClienteService.saveInscricaoPush(SLUG, new InscricaoPushRequestDTO(List.of("a", "b", "c"), ENDPOINT, chaveP256dh(), segredoAuth()));

        verify(inscricaoPushRepository).upsertInscricao(any(), eq(idNovo), eq(ENDPOINT), eq(chaveP256dh()), eq(segredoAuth()), any());
        verify(inscricaoPushRepository).upsertInscricao(any(), eq(idExistente), eq(ENDPOINT), eq(chaveP256dh()), eq(segredoAuth()), any());
        verify(inscricaoPushRepository, never()).upsertInscricao(any(), eq(idCheio), any(), any(), any(), any());
    }

    private static Pedido pedidoComId() {
        final UUID id = UUID.randomUUID();
        final Pedido pedido = Mockito.spy(new Pedido());
        Mockito.lenient().when(pedido.getId()).thenReturn(id);
        return pedido;
    }

    @Test
    @DisplayName("A consulta ignora token inválido e nem vai ao banco sem token válido")
    void findPedidos_TokenInvalido_Ignora() {
        restauranteAtivo();
        when(tokenService.validateTokenPedido("ruim")).thenReturn(null);

        assertThat(pedidoClienteService.findPedidos(SLUG, new ConsultaPedidosRequestDTO(List.of("ruim")))).isEmpty();
        verify(pedidoRepository, never()).findByIdInAndRestauranteIdOrderByCriadoEmDesc(any(), any());
    }

    @Test
    @DisplayName("A consulta devolve os pedidos dos tokens válidos com o texto de cada status")
    void findPedidos_TokenValido_DevolvePedidoComMensagem() {
        restauranteAtivo();
        final UUID pedidoId = UUID.randomUUID();
        final Pedido pedido = Mockito.spy(new Pedido());
        Mockito.lenient().when(pedido.getId()).thenReturn(pedidoId);
        pedido.setNumero(9);
        pedido.setStatus(StatusPedido.RECEBIDO);
        final var mensagem = new br.com.cardapio.modules.cardapio.pedido.model.PedidoMensagem();
        mensagem.setStatus(StatusPedido.RECEBIDO);
        pedido.getMensagens().add(mensagem);
        when(tokenService.validateTokenPedido("bom")).thenReturn(pedidoId);
        when(pedidoRepository.findByIdInAndRestauranteIdOrderByCriadoEmDesc(anyCollection(), any())).thenReturn(List.of(pedido));

        final var resposta = pedidoClienteService.findPedidos(SLUG, new ConsultaPedidosRequestDTO(List.of("bom", "ruim")));

        assertThat(resposta).hasSize(1);
        assertThat(resposta.get(0).restauranteNome()).isEqualTo("Café do Zé");
        assertThat(resposta.get(0).mensagens().get(0).texto()).isEqualTo(StatusPedido.RECEBIDO.textoPara(9));
    }

    private static void assertErro(final Runnable acao, final BusinessExceptionMessage mensagem) {
        assertThatThrownBy(acao::run).isInstanceOf(BusinessException.class).hasMessage(mensagem.getMessage());
    }

    private static String chaveP256dh() {
        final byte[] bytes = new byte[65];
        bytes[0] = 0x04;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String segredoAuth() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16]);
    }
}
