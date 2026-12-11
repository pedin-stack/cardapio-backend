package br.com.cardapio.modules.cardapio.pedido.dto.request;

import br.com.cardapio.modules.cardapio.pedido.validation.PadraoPedido;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Tokens dos pedidos que o navegador guardou; token inválido ou de outro restaurante é ignorado.
 */
@Schema(description = "Consulta de pedidos pelos tokens guardados no navegador")
public record ConsultaPedidosRequestDTO(

        @Schema(description = "Tokens de pedido (1 a 20)")
        @JsonProperty("tokens")
        @NotEmpty(message = "Informe ao menos um pedido.")
        @Size(max = PadraoPedido.MAXIMO_TOKENS, message = "Informe no máximo 20 pedidos.")
        List<@NotBlank(message = "Token vazio.") @Size(max = 1000, message = "Token inválido.") String> tokens
) {}
