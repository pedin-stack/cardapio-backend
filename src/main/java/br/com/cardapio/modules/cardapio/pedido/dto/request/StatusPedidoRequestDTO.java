package br.com.cardapio.modules.cardapio.pedido.dto.request;

import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Novo status do pedido.
 */
@Schema(description = "Novo status do pedido")
public record StatusPedidoRequestDTO(

        @Schema(description = "Status de destino", example = "EM_PREPARO")
        @JsonProperty("status")
        @NotNull(message = "Informe o status.")
        StatusPedido status
) {}
