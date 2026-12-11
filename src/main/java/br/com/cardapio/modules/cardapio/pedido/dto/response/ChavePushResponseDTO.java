package br.com.cardapio.modules.cardapio.pedido.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Chave pública VAPID que o navegador usa para se inscrever no push.
 */
@Schema(description = "Chave pública do push")
public record ChavePushResponseDTO(

        @Schema(description = "Ponto não comprimido de 65 bytes, em base64url")
        @JsonProperty("chave")
        String chave
) {}
