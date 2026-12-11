package br.com.cardapio.modules.cardapio.pedido.dto.request;

import br.com.cardapio.modules.cardapio.pedido.validation.PadraoPedido;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Item do pedido: o preço nunca vem do cliente, o servidor lê o do cardápio.
 */
@Schema(description = "Item do pedido")
public record PedidoItemRequestDTO(

        @Schema(description = "Item do cardápio")
        @JsonProperty("itemId")
        @NotNull(message = "Informe o item.")
        UUID itemId,

        @Schema(description = "Quantidade", example = "2")
        @JsonProperty("quantidade")
        @NotNull(message = "Informe a quantidade.")
        @Min(value = 1, message = "A quantidade mínima é 1.")
        @Max(value = PadraoPedido.QUANTIDADE_MAXIMA, message = "A quantidade máxima por item é 99.")
        Integer quantidade,

        @Schema(description = "Opção escolhida em cada grupo de especificação (grupo → opção)")
        @JsonProperty("escolhas")
        @Size(max = PadraoPedido.MAXIMO_ESCOLHAS_POR_ITEM, message = "Escolhas demais no item.")
        Map<@NotBlank(message = "Informe o grupo da escolha.") @Size(max = 60, message = "O grupo da escolha pode ter no máximo 60 caracteres.") String,
                @NotBlank(message = "Informe a opção escolhida.") @Size(max = 60, message = "A opção escolhida pode ter no máximo 60 caracteres.") String> escolhas,

        @Schema(description = "Adicionais do item")
        @JsonProperty("adicionalIds")
        @Size(max = PadraoPedido.MAXIMO_ADICIONAIS_POR_ITEM, message = "Adicionais demais no item.")
        List<@NotNull(message = "Informe o adicional.") UUID> adicionalIds
) {}
