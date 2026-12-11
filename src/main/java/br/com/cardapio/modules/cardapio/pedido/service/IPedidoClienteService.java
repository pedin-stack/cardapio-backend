package br.com.cardapio.modules.cardapio.pedido.service;

import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.modules.cardapio.pedido.dto.request.ConsultaPedidosRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.InscricaoPushRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.ChavePushResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoClienteResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoCriadoResponseDTO;

import java.util.List;
import java.util.Optional;

/**
 * Contrato dos pedidos do cardápio público (quem pede, sem conta).
 */
public interface IPedidoClienteService {

    /**
     * Cria o pedido, calculando os valores no servidor.
     *
     * @param tokenCliente valor do header {@code X-Cliente-Token} (pode ser nulo ou inválido; é ignorado)
     * @throws BusinessException {@code SERVICO_INDISPONIVEL}, {@code DELIVERY_INDISPONIVEL}, {@code NOT_FOUND} (item),
     *                           {@code ESCOLHA_OBRIGATORIA}, {@code ADICIONAL_INDISPONIVEL}, {@code TROCO_INSUFICIENTE},
     *                           {@code PEDIDOS_EM_ABERTO}
     */
    PedidoCriadoResponseDTO savePedido(String slug, PedidoRequestDTO dto, String tokenCliente);

    /**
     * Pedidos dos tokens informados, do mais novo ao mais antigo; token inválido ou de outro restaurante é ignorado.
     */
    List<PedidoClienteResponseDTO> findPedidos(String slug, ConsultaPedidosRequestDTO dto);

    /**
     * Inscreve o navegador no push dos pedidos informados.
     *
     * @throws BusinessException {@code INSCRICAO_PUSH_INVALIDA} se o endpoint ou as chaves forem inválidos
     */
    void saveInscricaoPush(String slug, InscricaoPushRequestDTO dto);

    /** Chave pública do push; vazio com o push desligado. */
    Optional<ChavePushResponseDTO> findChavePush();
}
