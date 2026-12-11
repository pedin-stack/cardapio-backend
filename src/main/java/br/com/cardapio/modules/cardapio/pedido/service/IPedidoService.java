package br.com.cardapio.modules.cardapio.pedido.service;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.modules.cardapio.pedido.dto.request.EntregadorPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.StatusPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.EntregadorResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * Contrato dos pedidos no painel do restaurante e nas entregas do entregador. O restaurante vem sempre da sessão.
 */
public interface IPedidoService {

    /** Pedidos em andamento (fora de ENTREGUE e CANCELADO), do mais antigo ao mais novo. */
    List<PedidoResponseDTO> findPedidosAtivos(UsuarioUserDetailsDTO usuarioLogado);

    /** Pedidos ENTREGUE e CANCELADO, os mais novos primeiro. */
    Page<PedidoResponseDTO> findPedidosConcluidos(UsuarioUserDetailsDTO usuarioLogado, Pageable pageable);

    /**
     * Muda o status. Pedir o status atual não tem efeito (sem mensagem nem push).
     *
     * @throws BusinessException {@code NOT_FOUND} (outro restaurante) ou {@code TRANSICAO_INVALIDA}
     */
    PedidoResponseDTO updateStatus(UsuarioUserDetailsDTO usuarioLogado, UUID id, StatusPedidoRequestDTO dto);

    /**
     * Atribui ou tira o entregador do pedido.
     *
     * @throws BusinessException {@code NOT_FOUND}, {@code TRANSICAO_INVALIDA} (pedido encerrado) ou
     *                           {@code ENTREGADOR_INVALIDO}
     */
    PedidoResponseDTO updateEntregador(UsuarioUserDetailsDTO usuarioLogado, UUID id, EntregadorPedidoRequestDTO dto);

    /** Entregadores ativos do restaurante, por nome. */
    List<EntregadorResponseDTO> findEntregadores(UsuarioUserDetailsDTO usuarioLogado);

    /** Entregas do entregador logado em PRONTO ou A_CAMINHO, do mais antigo ao mais novo. */
    List<PedidoResponseDTO> findEntregas(UsuarioUserDetailsDTO usuarioLogado);

    /**
     * O entregador marca a própria entrega como A_CAMINHO ou ENTREGUE.
     *
     * @throws BusinessException {@code NOT_FOUND} (entrega de outro entregador) ou {@code TRANSICAO_INVALIDA}
     */
    PedidoResponseDTO updateStatusEntrega(UsuarioUserDetailsDTO usuarioLogado, UUID pedidoId, StatusPedidoRequestDTO dto);
}
