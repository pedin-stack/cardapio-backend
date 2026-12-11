package br.com.cardapio.modules.cardapio.pedido.service;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.infrastructure.exception.BusinessExceptionMessage;
import br.com.cardapio.modules.cardapio.pedido.dto.request.EntregadorPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.StatusPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.EntregadorResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoItemResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import br.com.cardapio.modules.cardapio.pedido.event.PedidoAtualizadoEvent;
import br.com.cardapio.modules.cardapio.pedido.model.Pedido;
import br.com.cardapio.modules.cardapio.pedido.model.PedidoItem;
import br.com.cardapio.modules.cardapio.pedido.model.PedidoMensagem;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoRepository;
import br.com.cardapio.modules.core.perfil.model.Perfil;
import br.com.cardapio.modules.core.shared.util.RestauranteLogadoUtil;
import br.com.cardapio.modules.core.usuario.enums.StatusUsuario;
import br.com.cardapio.modules.core.usuario.model.Usuario;
import br.com.cardapio.modules.core.usuario.repository.IUsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Pedidos no painel do restaurante (gestor e funcionário) e nas entregas do entregador.
 */
@Service
@RequiredArgsConstructor
public class PedidoService implements IPedidoService {

    private static final Set<StatusPedido> STATUS_ATIVOS = EnumSet.of(
            StatusPedido.RECEBIDO, StatusPedido.EM_PREPARO, StatusPedido.PRONTO, StatusPedido.A_CAMINHO);
    private static final Set<StatusPedido> STATUS_CONCLUIDOS = EnumSet.of(StatusPedido.ENTREGUE, StatusPedido.CANCELADO);
    private static final Set<StatusPedido> STATUS_ENTREGAS = EnumSet.of(StatusPedido.PRONTO, StatusPedido.A_CAMINHO);
    /** O entregador só avança a entrega: sair para entregar e entregar. */
    private static final Set<StatusPedido> STATUS_DO_ENTREGADOR = EnumSet.of(StatusPedido.A_CAMINHO, StatusPedido.ENTREGUE);

    private final IPedidoRepository pedidoRepository;
    private final IUsuarioRepository usuarioRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<PedidoResponseDTO> findPedidosAtivos(final UsuarioUserDetailsDTO usuarioLogado) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        return pedidoRepository.findByRestauranteIdAndStatusInOrderByCriadoEmAsc(restauranteId, STATUS_ATIVOS).stream()
                .map(PedidoService::mapToPedidoResponseDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PedidoResponseDTO> findPedidosConcluidos(final UsuarioUserDetailsDTO usuarioLogado, final Pageable pageable) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        return pedidoRepository.findByRestauranteIdAndStatusInOrderByCriadoEmDesc(restauranteId, STATUS_CONCLUIDOS, pageable)
                .map(PedidoService::mapToPedidoResponseDTO);
    }

    @Override
    @Transactional
    public PedidoResponseDTO updateStatus(final UsuarioUserDetailsDTO usuarioLogado, final UUID id, final StatusPedidoRequestDTO dto) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        final Pedido pedido = pedidoRepository.findByIdAndRestauranteId(id, restauranteId)
                .orElseThrow(() -> new BusinessException(BusinessExceptionMessage.NOT_FOUND.getMessage()));
        applyStatus(pedido, dto.status());
        return mapToPedidoResponseDTO(pedido);
    }

    @Override
    @Transactional
    public PedidoResponseDTO updateEntregador(final UsuarioUserDetailsDTO usuarioLogado, final UUID id,
                                              final EntregadorPedidoRequestDTO dto) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        final Pedido pedido = pedidoRepository.findByIdAndRestauranteId(id, restauranteId)
                .orElseThrow(() -> new BusinessException(BusinessExceptionMessage.NOT_FOUND.getMessage()));
        if (pedido.getStatus().isFinal()) {
            throw new BusinessException(BusinessExceptionMessage.TRANSICAO_INVALIDA.getMessage());
        }
        pedido.setEntregador(dto.entregadorId() == null ? null : findEntregadorOrThrow(dto.entregadorId(), restauranteId));
        pedido.setAtualizadoEm(LocalDateTime.now());
        return mapToPedidoResponseDTO(pedido);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntregadorResponseDTO> findEntregadores(final UsuarioUserDetailsDTO usuarioLogado) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        return usuarioRepository.findByRestauranteIdAndPerfilNomeAndStatusOrderByNomeAsc(restauranteId, Perfil.ENTREGADOR, StatusUsuario.ATIVO)
                .stream()
                .map(PedidoService::mapToEntregadorResponseDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PedidoResponseDTO> findEntregas(final UsuarioUserDetailsDTO usuarioLogado) {
        RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        return pedidoRepository.findByEntregadorIdAndStatusInOrderByCriadoEmAsc(usuarioLogado.id(), STATUS_ENTREGAS).stream()
                .map(PedidoService::mapToPedidoResponseDTO)
                .toList();
    }

    @Override
    @Transactional
    public PedidoResponseDTO updateStatusEntrega(final UsuarioUserDetailsDTO usuarioLogado, final UUID pedidoId,
                                                 final StatusPedidoRequestDTO dto) {
        RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        final Pedido pedido = pedidoRepository.findByIdAndEntregadorId(pedidoId, usuarioLogado.id())
                .orElseThrow(() -> new BusinessException(BusinessExceptionMessage.NOT_FOUND.getMessage()));
        if (!STATUS_DO_ENTREGADOR.contains(dto.status())) {
            throw new BusinessException(BusinessExceptionMessage.TRANSICAO_INVALIDA.getMessage());
        }
        applyStatus(pedido, dto.status());
        return mapToPedidoResponseDTO(pedido);
    }

    // ---- Helpers Privados ----

    /** Status repetido não muda nada (sem mensagem nem push); mudança grava a mensagem e avisa o cliente depois do commit. */
    private void applyStatus(final Pedido pedido, final StatusPedido destino) {
        final StatusPedido atual = pedido.getStatus();
        if (atual == destino) {
            return;
        }
        if (!atual.podeIrPara(destino)) {
            throw new BusinessException(BusinessExceptionMessage.TRANSICAO_INVALIDA.getMessage());
        }
        pedido.setStatus(destino);
        pedido.setAtualizadoEm(LocalDateTime.now());
        final PedidoMensagem mensagem = new PedidoMensagem();
        mensagem.setPedido(pedido);
        mensagem.setStatus(destino);
        pedido.getMensagens().add(mensagem);
        eventPublisher.publishEvent(new PedidoAtualizadoEvent(
                pedido.getId(),
                pedido.getRestaurante().getNome(),
                destino.textoPara(pedido.getNumero()),
                "/" + pedido.getRestaurante().getSlug() + "?pedido=" + pedido.getId()));
    }

    private Usuario findEntregadorOrThrow(final UUID entregadorId, final UUID restauranteId) {
        return usuarioRepository.findById(entregadorId)
                .filter(usuario -> usuario.getRestaurante() != null && restauranteId.equals(usuario.getRestaurante().getId()))
                .filter(usuario -> Perfil.ENTREGADOR.equals(usuario.getPerfil().getNome()))
                .filter(usuario -> usuario.getStatus() == StatusUsuario.ATIVO)
                .orElseThrow(() -> new BusinessException(BusinessExceptionMessage.ENTREGADOR_INVALIDO.getMessage()));
    }

    // ---- Mappers ----

    public static PedidoResponseDTO mapToPedidoResponseDTO(final Pedido pedido) {
        return new PedidoResponseDTO(
                pedido.getId(),
                pedido.getNumero(),
                pedido.getStatus(),
                pedido.getCriadoEm(),
                pedido.getAtualizadoEm(),
                pedido.getNome(),
                pedido.getTelefone(),
                pedido.getEmail(),
                pedido.getEndereco(),
                pedido.getBairro(),
                pedido.getComplemento(),
                pedido.getLatitude(),
                pedido.getLongitude(),
                pedido.getItens().stream().map(PedidoService::mapToPedidoItemResponseDTO).toList(),
                pedido.getSubtotal(),
                pedido.getTaxaEntrega(),
                pedido.getTotal(),
                pedido.getFormaPagamento(),
                pedido.getTrocoPara(),
                pedido.getObservacao(),
                pedido.getEntregador() == null ? null : mapToEntregadorResponseDTO(pedido.getEntregador()));
    }

    public static PedidoItemResponseDTO mapToPedidoItemResponseDTO(final PedidoItem item) {
        return new PedidoItemResponseDTO(item.getNome(), item.getDetalhes(), item.getQuantidade(), item.getValorUnitario());
    }

    private static EntregadorResponseDTO mapToEntregadorResponseDTO(final Usuario entregador) {
        return new EntregadorResponseDTO(entregador.getId(), entregador.getNome());
    }
}
