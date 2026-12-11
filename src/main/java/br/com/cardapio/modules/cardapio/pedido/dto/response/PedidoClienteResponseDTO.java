package br.com.cardapio.modules.cardapio.pedido.dto.response;

import br.com.cardapio.modules.cardapio.pedido.enums.FormaPagamento;
import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Pedido visto por quem o fez. Não leva telefone, e-mail nem coordenadas (ADR 0005): o que o cliente já sabe
 * não precisa voltar e o token do pedido não deve vazar dados de contato.
 */
@Schema(description = "Pedido visto pelo cliente")
public record PedidoClienteResponseDTO(

        @JsonProperty("id")
        UUID id,

        @JsonProperty("numero")
        long numero,

        @JsonProperty("status")
        StatusPedido status,

        @JsonProperty("criadoEm")
        LocalDateTime criadoEm,

        @JsonProperty("restauranteNome")
        String restauranteNome,

        @JsonProperty("itens")
        List<PedidoItemResponseDTO> itens,

        @JsonProperty("subtotal")
        BigDecimal subtotal,

        @JsonProperty("taxaEntrega")
        BigDecimal taxaEntrega,

        @JsonProperty("total")
        BigDecimal total,

        @JsonProperty("formaPagamento")
        FormaPagamento formaPagamento,

        @JsonProperty("trocoPara")
        BigDecimal trocoPara,

        @JsonProperty("endereco")
        String endereco,

        @JsonProperty("bairro")
        String bairro,

        @JsonProperty("complemento")
        String complemento,

        @Schema(description = "Em ordem cronológica")
        @JsonProperty("mensagens")
        List<PedidoMensagemResponseDTO> mensagens
) {}
