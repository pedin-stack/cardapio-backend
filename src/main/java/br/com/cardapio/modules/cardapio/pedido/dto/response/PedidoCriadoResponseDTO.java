package br.com.cardapio.modules.cardapio.pedido.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Resposta da criação do pedido: o token é o que o navegador guarda para acompanhá-lo.
 */
@Schema(description = "Pedido criado")
public record PedidoCriadoResponseDTO(

        @JsonProperty("id")
        UUID id,

        @Schema(description = "Número do pedido no restaurante")
        @JsonProperty("numero")
        long numero,

        @Schema(description = "Token de acompanhamento do pedido")
        @JsonProperty("token")
        String token,

        @JsonProperty("total")
        BigDecimal total
) {}
