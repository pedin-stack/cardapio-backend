package br.com.cardapio.modules.cardapio.pedido.event;

import java.util.UUID;

/**
 * Publicado quando o pedido muda de status; o listener avisa o cliente por push depois do commit.
 * Trafega só o id e o texto pronto, nunca a entidade (ADR 0004).
 */
public record PedidoAtualizadoEvent(UUID pedidoId, String titulo, String corpo, String url) {
}
