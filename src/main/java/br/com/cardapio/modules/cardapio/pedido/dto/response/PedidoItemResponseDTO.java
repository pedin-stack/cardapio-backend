package br.com.cardapio.modules.cardapio.pedido.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Linha do pedido como o cliente a viu.
 */
@Schema(description = "Item do pedido")
public record PedidoItemResponseDTO(

        @JsonProperty("nome")
        String nome,

        @Schema(description = "Opções escolhidas e adicionais")
        @JsonProperty("detalhes")
        String detalhes,

        @JsonProperty("quantidade")
        int quantidade,

        @JsonProperty("valorUnitario")
        BigDecimal valorUnitario
) {}
