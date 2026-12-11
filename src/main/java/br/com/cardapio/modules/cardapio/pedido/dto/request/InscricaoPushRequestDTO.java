package br.com.cardapio.modules.cardapio.pedido.dto.request;

import br.com.cardapio.modules.cardapio.pedido.validation.PadraoPedido;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Inscrição de push do navegador para avisar a mudança de status dos pedidos informados.
 */
@Schema(description = "Inscrição de push do navegador")
public record InscricaoPushRequestDTO(

        @Schema(description = "Tokens dos pedidos a acompanhar (1 a 20)")
        @JsonProperty("tokens")
        @NotEmpty(message = "Informe ao menos um pedido.")
        @Size(max = PadraoPedido.MAXIMO_TOKENS, message = "Informe no máximo 20 pedidos.")
        List<@NotBlank(message = "Token vazio.") @Size(max = 1000, message = "Token inválido.") String> tokens,

        @Schema(description = "Endpoint do serviço de push do navegador")
        @JsonProperty("endpoint")
        @NotBlank(message = "Informe o endpoint.")
        @Pattern(regexp = "^https://.*", message = "Endpoint inválido.")
        @Size(max = 500, message = "Endpoint inválido.")
        String endpoint,

        @Schema(description = "Chave pública do navegador (base64url)")
        @JsonProperty("p256dh")
        @NotBlank(message = "Informe a chave p256dh.")
        @Pattern(regexp = PadraoPedido.REGEX_BASE64_URL, message = "Chave inválida.")
        @Size(max = 100, message = "Chave inválida.")
        String p256dh,

        @Schema(description = "Segredo de autenticação do navegador (base64url)")
        @JsonProperty("auth")
        @NotBlank(message = "Informe o segredo de autenticação.")
        @Pattern(regexp = PadraoPedido.REGEX_BASE64_URL, message = "Segredo inválido.")
        @Size(max = 40, message = "Segredo inválido.")
        String auth
) {}
