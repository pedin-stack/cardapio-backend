package br.com.cardapio.modules.core.restaurante.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Configuração do delivery editada pelo gestor no próprio painel.
 */
@Schema(description = "Delivery do restaurante logado")
public record RestauranteDeliveryRequestDTO(

        @Schema(description = "Se o cardápio aceita pedidos de delivery", example = "true")
        @JsonProperty("deliveryAtivo")
        @NotNull(message = "Informe se o delivery está ativo.")
        Boolean deliveryAtivo,

        @Schema(description = "Taxa de entrega em reais", example = "5.00")
        @JsonProperty("taxaEntrega")
        @NotNull(message = "Informe a taxa de entrega (0 para entrega grátis).")
        @DecimalMin(value = "0.00", message = "A taxa de entrega não pode ser negativa.")
        @Digits(integer = 8, fraction = 2, message = "A taxa de entrega aceita até 8 dígitos e 2 casas decimais.")
        BigDecimal taxaEntrega
) {}
