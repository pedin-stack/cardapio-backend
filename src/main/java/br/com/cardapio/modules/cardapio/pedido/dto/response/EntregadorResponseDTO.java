package br.com.cardapio.modules.cardapio.pedido.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Entregador em resumo (id e nome).
 */
@Schema(description = "Entregador")
public record EntregadorResponseDTO(

        @JsonProperty("id")
        UUID id,

        @JsonProperty("nome")
        String nome
) {}
