package br.com.cardapio.modules.cardapio.pedido.service;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.infrastructure.exception.BusinessExceptionMessage;
import br.com.cardapio.modules.cardapio.pedido.dto.request.EntregadorPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.StatusPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import br.com.cardapio.modules.cardapio.pedido.event.PedidoAtualizadoEvent;
import br.com.cardapio.modules.cardapio.pedido.model.Pedido;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoRepository;
import br.com.cardapio.modules.core.perfil.model.Perfil;
import br.com.cardapio.modules.core.restaurante.model.Restaurante;
import br.com.cardapio.modules.core.usuario.enums.StatusUsuario;
import br.com.cardapio.modules.core.usuario.model.Usuario;
import br.com.cardapio.modules.core.usuario.repository.IUsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    private final UUID restauranteId = UUID.randomUUID();
    private final UUID pedidoId = UUID.randomUUID();
    private final UUID entregadorId = UUID.randomUUID();

    @Mock
    private IPedidoRepository pedidoRepository;
    @Mock
    private IUsuarioRepository usuarioRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private PedidoService pedidoService;

    private UsuarioUserDetailsDTO usuarioLogado(final UUID id, final UUID idDoRestaurante, final String perfil) {
        return new UsuarioUserDetailsDTO(id, "Nome", "u@cafe.com", "h", StatusUsuario.ATIVO, perfil, idDoRestaurante, true, Set.of());
    }

    private Restaurante restaurante(final UUID id) {
        final Restaurante restaurante = Mockito.spy(new Restaurante());
        Mockito.lenient().when(restaurante.getId()).thenReturn(id);
        restaurante.setNome("Café do Zé");
        restaurante.setSlug("cafe-do-ze");
        return restaurante;
    }

    private Pedido pedido(final StatusPedido status) {
        final Pedido pedido = Mockito.spy(new Pedido());
        Mockito.lenient().when(pedido.getId()).thenReturn(pedidoId);
        pedido.setRestaurante(restaurante(restauranteId));
        pedido.setNumero(7);
        pedido.setStatus(status);
        return pedido;
    }

    private Usuario entregador(final UUID idDoRestaurante, final String perfil, final StatusUsuario status) {
        final Usuario usuario = Mockito.spy(new Usuario());
        Mockito.lenient().when(usuario.getId()).thenReturn(entregadorId);
        usuario.setNome("Beto");
        usuario.setStatus(status);
        final Perfil perfilEntidade = new Perfil();
        perfilEntidade.setNome(perfil);
        usuario.setPerfil(perfilEntidade);
        usuario.setRestaurante(restaurante(idDoRestaurante));
        return usuario;
    }

    private PedidoResponseDTO atualizar(final Pedido pedido, final StatusPedido destino) {
        when(pedidoRepository.findByIdAndRestauranteId(pedidoId, restauranteId)).thenReturn(Optional.of(pedido));
        return pedidoService.updateStatus(usuarioLogado(UUID.randomUUID(), restauranteId, Perfil.GESTOR_RESTAURANTE), pedidoId,
                new StatusPedidoRequestDTO(destino));
    }

    @Test
    @DisplayName("Transição válida grava a mensagem e publica o evento com o texto do status e a url do pedido")
    void updateStatus_TransicaoValida_GravaMensagemEPublicaEvento() {
        final Pedido pedido = pedido(StatusPedido.RECEBIDO);

        final PedidoResponseDTO resposta = atualizar(pedido, StatusPedido.EM_PREPARO);

        assertThat(resposta.status()).isEqualTo(StatusPedido.EM_PREPARO);
        assertThat(pedido.getMensagens()).hasSize(1);
        assertThat(pedido.getMensagens().get(0).getStatus()).isEqualTo(StatusPedido.EM_PREPARO);
        final ArgumentCaptor<PedidoAtualizadoEvent> evento = ArgumentCaptor.forClass(PedidoAtualizadoEvent.class);
        verify(eventPublisher).publishEvent(evento.capture());
        assertThat(evento.getValue()).isEqualTo(new PedidoAtualizadoEvent(
                pedidoId, "Café do Zé", StatusPedido.EM_PREPARO.textoPara(7), "/cafe-do-ze?pedido=" + pedidoId));
    }

    @Test
    @DisplayName("Cancelar é permitido até PRONTO")
    void updateStatus_CancelarEmPreparo_Permite() {
        final Pedido pedido = pedido(StatusPedido.EM_PREPARO);

        assertThat(atualizar(pedido, StatusPedido.CANCELADO).status()).isEqualTo(StatusPedido.CANCELADO);
    }

    @Test
    @DisplayName("Pular etapa, sair de pedido encerrado ou cancelar a caminho é TRANSICAO_INVALIDA e não publica nada")
    void updateStatus_TransicaoInvalida_LancaTransicaoInvalida() {
        for (final StatusPedido[] par : new StatusPedido[][]{
                {StatusPedido.RECEBIDO, StatusPedido.PRONTO},
                {StatusPedido.ENTREGUE, StatusPedido.EM_PREPARO},
                {StatusPedido.A_CAMINHO, StatusPedido.CANCELADO},
                {StatusPedido.CANCELADO, StatusPedido.RECEBIDO}}) {
            final Pedido pedido = pedido(par[0]);

            assertThatThrownBy(() -> atualizar(pedido, par[1]))
                    .isInstanceOf(BusinessException.class)
                    .hasMessage(BusinessExceptionMessage.TRANSICAO_INVALIDA.getMessage());
            assertThat(pedido.getStatus()).isEqualTo(par[0]);
        }
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Pedir o status atual não grava mensagem nem publica evento")
    void updateStatus_StatusRepetido_NaoMudaNada() {
        final Pedido pedido = pedido(StatusPedido.EM_PREPARO);

        final PedidoResponseDTO resposta = atualizar(pedido, StatusPedido.EM_PREPARO);

        assertThat(resposta.status()).isEqualTo(StatusPedido.EM_PREPARO);
        assertThat(pedido.getMensagens()).isEmpty();
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Pedido de outro restaurante não é encontrado")
    void updateStatus_PedidoDeOutroRestaurante_LancaNotFound() {
        when(pedidoRepository.findByIdAndRestauranteId(pedidoId, restauranteId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pedidoService.updateStatus(
                usuarioLogado(UUID.randomUUID(), restauranteId, Perfil.GESTOR_RESTAURANTE), pedidoId, new StatusPedidoRequestDTO(StatusPedido.EM_PREPARO)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BusinessExceptionMessage.NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("Entregador sem a entrega não a encontra")
    void updateStatusEntrega_EntregaDeOutro_LancaNotFound() {
        when(pedidoRepository.findByIdAndEntregadorId(pedidoId, entregadorId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pedidoService.updateStatusEntrega(
                usuarioLogado(entregadorId, restauranteId, Perfil.ENTREGADOR), pedidoId, new StatusPedidoRequestDTO(StatusPedido.A_CAMINHO)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BusinessExceptionMessage.NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("Entregador só marca A_CAMINHO ou ENTREGUE")
    void updateStatusEntrega_StatusDeCozinha_LancaTransicaoInvalida() {
        final Pedido pedido = pedido(StatusPedido.RECEBIDO);
        when(pedidoRepository.findByIdAndEntregadorId(pedidoId, entregadorId)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> pedidoService.updateStatusEntrega(
                usuarioLogado(entregadorId, restauranteId, Perfil.ENTREGADOR), pedidoId, new StatusPedidoRequestDTO(StatusPedido.EM_PREPARO)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BusinessExceptionMessage.TRANSICAO_INVALIDA.getMessage());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Entregador sai para a entrega: PRONTO vira A_CAMINHO e o cliente é avisado")
    void updateStatusEntrega_ProntoParaACaminho_PublicaEvento() {
        final Pedido pedido = pedido(StatusPedido.PRONTO);
        when(pedidoRepository.findByIdAndEntregadorId(pedidoId, entregadorId)).thenReturn(Optional.of(pedido));

        final PedidoResponseDTO resposta = pedidoService.updateStatusEntrega(
                usuarioLogado(entregadorId, restauranteId, Perfil.ENTREGADOR), pedidoId, new StatusPedidoRequestDTO(StatusPedido.A_CAMINHO));

        assertThat(resposta.status()).isEqualTo(StatusPedido.A_CAMINHO);
        verify(eventPublisher).publishEvent(any(PedidoAtualizadoEvent.class));
    }

    @Test
    @DisplayName("Entregador de outro restaurante, com outro perfil ou inativo é ENTREGADOR_INVALIDO")
    void updateEntregador_EntregadorInvalido_LancaEntregadorInvalido() {
        final Pedido pedido = pedido(StatusPedido.PRONTO);
        when(pedidoRepository.findByIdAndRestauranteId(pedidoId, restauranteId)).thenReturn(Optional.of(pedido));
        final UsuarioUserDetailsDTO gestor = usuarioLogado(UUID.randomUUID(), restauranteId, Perfil.GESTOR_RESTAURANTE);

        for (final Usuario candidato : new Usuario[]{
                entregador(UUID.randomUUID(), Perfil.ENTREGADOR, StatusUsuario.ATIVO),
                entregador(restauranteId, Perfil.FUNCIONARIO_RESTAURANTE, StatusUsuario.ATIVO),
                entregador(restauranteId, Perfil.ENTREGADOR, StatusUsuario.INATIVO)}) {
            when(usuarioRepository.findById(entregadorId)).thenReturn(Optional.of(candidato));

            assertThatThrownBy(() -> pedidoService.updateEntregador(gestor, pedidoId, new EntregadorPedidoRequestDTO(entregadorId)))
                    .isInstanceOf(BusinessException.class)
                    .hasMessage(BusinessExceptionMessage.ENTREGADOR_INVALIDO.getMessage());
        }
        assertThat(pedido.getEntregador()).isNull();
    }

    @Test
    @DisplayName("Entregador ativo do restaurante é atribuído e nulo desatribui")
    void updateEntregador_EntregadorValido_AtribuiEDesatribui() {
        final Pedido pedido = pedido(StatusPedido.PRONTO);
        when(pedidoRepository.findByIdAndRestauranteId(pedidoId, restauranteId)).thenReturn(Optional.of(pedido));
        final Usuario ativo = entregador(restauranteId, Perfil.ENTREGADOR, StatusUsuario.ATIVO);
        when(usuarioRepository.findById(entregadorId)).thenReturn(Optional.of(ativo));
        final UsuarioUserDetailsDTO gestor = usuarioLogado(UUID.randomUUID(), restauranteId, Perfil.GESTOR_RESTAURANTE);

        final PedidoResponseDTO atribuido = pedidoService.updateEntregador(gestor, pedidoId, new EntregadorPedidoRequestDTO(entregadorId));
        assertThat(atribuido.entregador().id()).isEqualTo(entregadorId);

        final PedidoResponseDTO livre = pedidoService.updateEntregador(gestor, pedidoId, new EntregadorPedidoRequestDTO(null));
        assertThat(livre.entregador()).isNull();
    }

    @Test
    @DisplayName("Pedido encerrado não troca de entregador")
    void updateEntregador_PedidoFinal_LancaTransicaoInvalida() {
        final Pedido encerrado = pedido(StatusPedido.ENTREGUE);
        when(pedidoRepository.findByIdAndRestauranteId(pedidoId, restauranteId)).thenReturn(Optional.of(encerrado));

        assertThatThrownBy(() -> pedidoService.updateEntregador(
                usuarioLogado(UUID.randomUUID(), restauranteId, Perfil.GESTOR_RESTAURANTE), pedidoId, new EntregadorPedidoRequestDTO(null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BusinessExceptionMessage.TRANSICAO_INVALIDA.getMessage());
    }
}
