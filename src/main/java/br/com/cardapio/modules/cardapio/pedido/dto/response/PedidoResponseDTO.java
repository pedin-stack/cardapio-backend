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
 * Pedido no painel do restaurante e na lista de entregas (com contato e coordenadas de entrega).
 */
@Schema(description = "Pedido no painel")
public record PedidoResponseDTO(

        @JsonProperty("id")
        UUID id,

        @JsonProperty("numero")
        long numero,

        @JsonProperty("status")
        StatusPedido status,

        @JsonProperty("criadoEm")
        LocalDateTime criadoEm,

        @JsonProperty("atualizadoEm")
        LocalDateTime atualizadoEm,

        @JsonProperty("nome")
        String nome,

        @JsonProperty("telefone")
        String telefone,

        @JsonProperty("email")
        String email,

        @JsonProperty("endereco")
        String endereco,

        @JsonProperty("bairro")
        String bairro,

        @JsonProperty("complemento")
        String complemento,

        @JsonProperty("latitude")
        BigDecimal latitude,

        @JsonProperty("longitude")
        BigDecimal longitude,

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

        @JsonProperty("observacao")
        String observacao,

        @JsonProperty("entregador")
        EntregadorResponseDTO entregador
) {}
