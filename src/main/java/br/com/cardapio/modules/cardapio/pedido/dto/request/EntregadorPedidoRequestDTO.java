package br.com.cardapio.modules.cardapio.pedido.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Entregador do pedido; nulo tira o entregador atual.
 */
@Schema(description = "Entregador do pedido")
public record EntregadorPedidoRequestDTO(

        @Schema(description = "Entregador ativo do restaurante; nulo desatribui")
        @JsonProperty("entregadorId")
        UUID entregadorId
) {}
