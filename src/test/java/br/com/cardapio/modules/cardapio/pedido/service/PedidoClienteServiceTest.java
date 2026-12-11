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
import org.mockito.InOrder;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoClienteServiceTest {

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
        restaurante.setDeliveryAtivo(true);
        restaurante.setTaxaEntrega(new BigDecimal("5.00"));
    }

    private void restauranteAtivo() {
        when(restauranteRepository.findBySlugAndAtivoTrue(SLUG)).thenReturn(Optional.of(restaurante));
    }

    private ItemCardapio item(final String valor, final Especificacao... especificacoes) {
        final ItemCardapio item = Mockito.spy(new ItemCardapio());
        Mockito.lenient().when(item.getId()).thenReturn(UUID.randomUUID());
        item.setNome("Hambúrguer");
        item.setValor(new BigDecimal(valor));
        item.setEspecificacoes(List.of(especificacoes));
        when(itemCardapioRepository.findByIdInAndRestauranteId(anyCollection(), any())).thenReturn(List.of(item));
        return item;
    }

    private Adicional adicional(final String valor, final ItemCardapio... ligadosA) {
        final Adicional adicional = Mockito.spy(new Adicional());
        Mockito.lenient().when(adicional.getId()).thenReturn(UUID.randomUUID());
        adicional.setNome("Bacon");
        adicional.setValor(new BigDecimal(valor));
        adicional.setItens(List.of(ligadosA));
        when(adicionalRepository.findByRestauranteId(restauranteId)).thenReturn(List.of(adicional));
        return adicional;
    }

    private static PedidoRequestDTO pedido(final PedidoItemRequestDTO item, final FormaPagamento forma, final BigDecimal trocoPara) {
        return new PedidoRequestDTO(List.of(item), " Maria ", "74999998888", " Maria@Email.COM ", "Rua A, 1", "Centro", null,
                new BigDecimal("-12.123456789"), new BigDecimal("-38.5"), forma, trocoPara, null);
    }

    private static PedidoItemRequestDTO linha(final ItemCardapio item, final int quantidade, final Map<String, String> escolhas,
                                              final List<UUID> adicionalIds) {
        return new PedidoItemRequestDTO(item.getId(), quantidade, escolhas, adicionalIds);
    }

    private static void assertErro(final Runnable acao, final BusinessExceptionMessage mensagem) {
        assertThatThrownBy(acao::run).isInstanceOf(BusinessException.class).hasMessage(mensagem.getMessage());
    }

    private void salvarEDevolverPedido() {
        when(pedidoRepository.incrementUltimoNumeroPedido(restauranteId)).thenReturn(42L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        when(tokenService.generateTokenPedido(any())).thenReturn("token-do-pedido");
    }

    @Test
    @DisplayName("O preço, o subtotal e o total vêm do cardápio e do restaurante, nunca do cliente")
    void savePedido_PedidoValido_CalculaOsValoresNoServidor() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00", new Especificacao("Ponto", List.of("Mal passado", "Ao ponto")));
        final Adicional bacon = adicional("2.50", item);
        salvarEDevolverPedido();

        final PedidoCriadoResponseDTO resposta = pedidoClienteService.savePedido(SLUG,
                pedido(linha(item, 2, Map.of("Ponto", "Ao ponto", "Desconhecido", "x"), List.of(bacon.getId(), bacon.getId())), FormaPagamento.PIX, null), null);

        final ArgumentCaptor<Pedido> salvo = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(salvo.capture());
        final Pedido pedido = salvo.getValue();
        assertThat(pedido.getItens()).hasSize(1);
        assertThat(pedido.getItens().get(0).getValorUnitario()).isEqualByComparingTo("12.50");
        assertThat(pedido.getItens().get(0).getDetalhes()).isEqualTo("Ao ponto · + Bacon");
        assertThat(pedido.getSubtotal()).isEqualByComparingTo("25.00");
        assertThat(pedido.getTaxaEntrega()).isEqualByComparingTo("5.00");
        assertThat(pedido.getTotal()).isEqualByComparingTo("30.00");
        assertThat(pedido.getNumero()).isEqualTo(42);
        assertThat(pedido.getStatus()).isEqualTo(StatusPedido.RECEBIDO);
        assertThat(pedido.getMensagens()).extracting("status").containsExactly(StatusPedido.RECEBIDO);
        assertThat(pedido.getNome()).isEqualTo("Maria");
        assertThat(pedido.getEmail()).isEqualTo("maria@email.com");
        assertThat(pedido.getLatitude()).isEqualByComparingTo("-12.123457");
        assertThat(resposta.numero()).isEqualTo(42);
        assertThat(resposta.token()).isEqualTo("token-do-pedido");
        assertThat(resposta.total()).isEqualByComparingTo("30.00");
    }

    @Test
    @DisplayName("Adicional ligado a outro item é recusado")
    void savePedido_AdicionalDeOutroItem_LancaAdicionalIndisponivel() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00");
        final ItemCardapio outroItem = Mockito.spy(new ItemCardapio());
        Mockito.lenient().when(outroItem.getId()).thenReturn(UUID.randomUUID());
        final Adicional deOutroItem = adicional("2.50", outroItem);

        assertErro(() -> pedidoClienteService.savePedido(SLUG,
                pedido(linha(item, 1, null, List.of(deOutroItem.getId())), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.ADICIONAL_INDISPONIVEL);
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Grupo de especificação sem escolha, ou com opção que não existe, é recusado")
    void savePedido_EscolhaFaltando_LancaEscolhaObrigatoria() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00", new Especificacao("Ponto", List.of("Mal passado", "Ao ponto")));

        assertErro(() -> pedidoClienteService.savePedido(SLUG, pedido(linha(item, 1, null, null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.ESCOLHA_OBRIGATORIA);
        assertErro(() -> pedidoClienteService.savePedido(SLUG, pedido(linha(item, 1, Map.of("Ponto", "Queimado"), null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.ESCOLHA_OBRIGATORIA);
    }

    @Test
    @DisplayName("Pedido sem itens, com itens demais ou quantidade fora de 1 a 99 é recusado no service")
    void savePedido_LimitesDoPedido_LancaMensagensDeLimite() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00");
        final PedidoRequestDTO base = pedido(linha(item, 1, null, null), FormaPagamento.PIX, null);
        final PedidoRequestDTO semItens = new PedidoRequestDTO(List.of(), base.nome(), base.telefone(), null, base.endereco(), base.bairro(),
                null, base.latitude(), base.longitude(), base.formaPagamento(), null, null);

        assertErro(() -> pedidoClienteService.savePedido(SLUG, semItens, null), BusinessExceptionMessage.PEDIDO_ITENS_INVALIDOS);
        assertErro(() -> pedidoClienteService.savePedido(SLUG, pedido(linha(item, 100, null, null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.PEDIDO_QUANTIDADE_INVALIDA);
    }

    @Test
    @DisplayName("Item inativo ou de outro restaurante não existe para o pedido")
    void savePedido_ItemForaDoCardapio_LancaNotFound() {
        restauranteAtivo();
        when(itemCardapioRepository.findByIdInAndRestauranteId(anyCollection(), any())).thenReturn(List.of());

        assertErro(() -> pedidoClienteService.savePedido(SLUG,
                pedido(new PedidoItemRequestDTO(UUID.randomUUID(), 1, null, null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.NOT_FOUND);
    }

    @Test
    @DisplayName("Delivery desligado, ou número não reservado, responde DELIVERY_INDISPONIVEL")
    void savePedido_DeliveryDesligado_LancaDeliveryIndisponivel() {
        restaurante.setDeliveryAtivo(false);
        restauranteAtivo();

        assertErro(() -> pedidoClienteService.savePedido(SLUG,
                pedido(new PedidoItemRequestDTO(UUID.randomUUID(), 1, null, null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.DELIVERY_INDISPONIVEL);
        verify(pedidoRepository, never()).incrementUltimoNumeroPedido(any());
    }

    @Test
    @DisplayName("Se o restaurante desligou o delivery no meio do pedido, o número vem nulo e o pedido é recusado")
    void savePedido_NumeroNaoReservado_LancaDeliveryIndisponivel() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00");
        when(pedidoRepository.incrementUltimoNumeroPedido(restauranteId)).thenReturn(null);

        assertErro(() -> pedidoClienteService.savePedido(SLUG, pedido(linha(item, 1, null, null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.DELIVERY_INDISPONIVEL);
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Restaurante inexistente ou desativado responde 'Serviço indisponível'")
    void savePedido_RestauranteInativo_LancaServicoIndisponivel() {
        when(restauranteRepository.findBySlugAndAtivoTrue(SLUG)).thenReturn(Optional.empty());

        assertErro(() -> pedidoClienteService.savePedido(SLUG,
                pedido(new PedidoItemRequestDTO(UUID.randomUUID(), 1, null, null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.SERVICO_INDISPONIVEL);
    }

    @Test
    @DisplayName("Troco menor que o total é recusado; fora do dinheiro o troco é descartado")
    void savePedido_Troco_ValidaSoNoDinheiro() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00");

        assertErro(() -> pedidoClienteService.savePedido(SLUG,
                pedido(linha(item, 1, null, null), FormaPagamento.DINHEIRO, new BigDecimal("14.99")), null),
                BusinessExceptionMessage.TROCO_INSUFICIENTE);

        salvarEDevolverPedido();
        pedidoClienteService.savePedido(SLUG, pedido(linha(item, 1, null, null), FormaPagamento.CARTAO, new BigDecimal("1.00")), null);
        final ArgumentCaptor<Pedido> salvo = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(salvo.capture());
        assertThat(salvo.getValue().getTrocoPara()).isNull();
    }

    @Test
    @DisplayName("Dois pedidos aguardando o restaurante no mesmo telefone bloqueiam o terceiro")
    void savePedido_PedidosEmAberto_LancaPedidosEmAberto() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00");
        // A contagem vem depois do incremento (que serializa os pedidos do restaurante); o rollback desfaz o número.
        when(pedidoRepository.incrementUltimoNumeroPedido(restauranteId)).thenReturn(3L);
        when(pedidoRepository.countByRestauranteIdAndTelefoneAndStatus(restauranteId, "74999998888", StatusPedido.RECEBIDO)).thenReturn(2L);

        assertErro(() -> pedidoClienteService.savePedido(SLUG, pedido(linha(item, 1, null, null), FormaPagamento.PIX, null), null),
                BusinessExceptionMessage.PEDIDOS_EM_ABERTO);
        verify(pedidoRepository, never()).save(any());
        final InOrder ordem = Mockito.inOrder(pedidoRepository);
        ordem.verify(pedidoRepository).incrementUltimoNumeroPedido(restauranteId);
        ordem.verify(pedidoRepository).countByRestauranteIdAndTelefoneAndStatus(restauranteId, "74999998888", StatusPedido.RECEBIDO);
    }

    @Test
    @DisplayName("Token de cliente inválido é ignorado; o válido liga o pedido ao cliente")
    void savePedido_TokenDeCliente_IgnoraInvalidoELigaValido() {
        restauranteAtivo();
        final ItemCardapio item = item("10.00");
        salvarEDevolverPedido();
        final UUID clienteId = UUID.randomUUID();
        final Cliente cliente = new Cliente();
        when(tokenService.validateTokenCliente("ruim")).thenReturn(null);
        when(tokenService.validateTokenCliente("bom")).thenReturn(clienteId);
        when(clienteRepository.findByIdAndRestauranteId(clienteId, restauranteId)).thenReturn(Optional.of(cliente));

        pedidoClienteService.savePedido(SLUG, pedido(linha(item, 1, null, null), FormaPagamento.PIX, null), "ruim");
        pedidoClienteService.savePedido(SLUG, pedido(linha(item, 1, null, null), FormaPagamento.PIX, null), "bom");

        final ArgumentCaptor<Pedido> salvos = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, Mockito.times(2)).save(salvos.capture());
        assertThat(salvos.getAllValues().get(0).getCliente()).isNull();
        assertThat(salvos.getAllValues().get(1).getCliente()).isSameAs(cliente);
    }
}
