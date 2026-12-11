package br.com.cardapio.modules.cardapio.pedido.dto.response;

import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * Aviso de mudança de status mostrado ao cliente.
 */
@Schema(description = "Mensagem de status do pedido")
public record PedidoMensagemResponseDTO(

        @JsonProperty("status")
        StatusPedido status,

        @JsonProperty("texto")
        String texto,

        @JsonProperty("criadoEm")
        LocalDateTime criadoEm
) {}
