package br.com.cardapio.modules.cardapio.pedido.dto.request;

import br.com.cardapio.modules.cardapio.pedido.enums.FormaPagamento;
import br.com.cardapio.modules.cardapio.pedido.validation.PadraoPedido;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Pedido de delivery feito no cardápio público. Telefone chega só com dígitos (o front tira a máscara).
 */
@Schema(description = "Pedido de delivery")
public record PedidoRequestDTO(

        @Schema(description = "Itens do pedido")
        @JsonProperty("itens")
        @NotEmpty(message = "Escolha ao menos um item.")
        @Size(max = PadraoPedido.MAXIMO_ITENS, message = "O pedido pode ter no máximo 30 itens.")
        List<@NotNull(message = "Item inválido.") @Valid PedidoItemRequestDTO> itens,

        @Schema(description = "Nome de quem recebe", example = "Maria Souza")
        @JsonProperty("nome")
        @NotBlank(message = "Informe seu nome.")
        @Size(max = 120, message = "O nome não pode exceder 120 caracteres.")
        String nome,

        @Schema(description = "Telefone com DDD, só dígitos", example = "74999998888")
        @JsonProperty("telefone")
        @NotBlank(message = "Informe seu telefone.")
        @Pattern(regexp = PadraoPedido.REGEX_TELEFONE, message = "Informe o telefone com DDD.")
        String telefone,

        @Schema(description = "E-mail (opcional)")
        @JsonProperty("email")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 160, message = "O e-mail não pode exceder 160 caracteres.")
        String email,

        @Schema(description = "Rua e número", example = "Rua das Flores, 120")
        @JsonProperty("endereco")
        @NotBlank(message = "Informe o endereço.")
        @Size(max = 200, message = "O endereço não pode exceder 200 caracteres.")
        String endereco,

        @Schema(description = "Bairro")
        @JsonProperty("bairro")
        @NotBlank(message = "Informe o bairro.")
        @Size(max = 80, message = "O bairro não pode exceder 80 caracteres.")
        String bairro,

        @Schema(description = "Apartamento, bloco ou referência")
        @JsonProperty("complemento")
        @Size(max = 120, message = "O complemento não pode exceder 120 caracteres.")
        String complemento,

        @Schema(description = "Latitude do ponto de entrega")
        @JsonProperty("latitude")
        @NotNull(message = "Marque o ponto de entrega no mapa.")
        @DecimalMin(value = "-90", message = "Latitude inválida.")
        @DecimalMax(value = "90", message = "Latitude inválida.")
        BigDecimal latitude,

        @Schema(description = "Longitude do ponto de entrega")
        @JsonProperty("longitude")
        @NotNull(message = "Marque o ponto de entrega no mapa.")
        @DecimalMin(value = "-180", message = "Longitude inválida.")
        @DecimalMax(value = "180", message = "Longitude inválida.")
        BigDecimal longitude,

        @Schema(description = "Forma de pagamento na entrega")
        @JsonProperty("formaPagamento")
        @NotNull(message = "Escolha a forma de pagamento.")
        FormaPagamento formaPagamento,

        @Schema(description = "Troco para quanto (só com dinheiro)")
        @JsonProperty("trocoPara")
        @DecimalMin(value = "0.00", message = "O troco não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "Valor de troco inválido.")
        BigDecimal trocoPara,

        @Schema(description = "Observação para o restaurante")
        @JsonProperty("observacao")
        @Size(max = 300, message = "A observação não pode exceder 300 caracteres.")
        String observacao
) {}
