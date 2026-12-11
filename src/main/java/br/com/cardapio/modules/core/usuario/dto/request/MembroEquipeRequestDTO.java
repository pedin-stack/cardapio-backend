package br.com.cardapio.modules.core.usuario.dto.request;

import br.com.cardapio.modules.core.usuario.enums.PapelEquipe;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cadastro de um membro da equipe pelo gestor.
 */
@Schema(description = "Novo membro da equipe do restaurante")
public record MembroEquipeRequestDTO(

        @Schema(description = "Nome", example = "Beto Entregas")
        @JsonProperty("nome")
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 100, message = "O nome não pode exceder 100 caracteres.")
        String nome,

        @Schema(description = "E-mail de login", example = "beto@cafe.com")
        @JsonProperty("email")
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 100, message = "O e-mail não pode exceder 100 caracteres.")
        String email,

        @Schema(description = "Senha inicial", example = "S3nh@Forte")
        @JsonProperty("senha")
        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres.")
        String senha,

        @Schema(description = "Papel na equipe", example = "ENTREGADOR")
        @JsonProperty("papel")
        @NotNull(message = "Informe o papel.")
        PapelEquipe papel
) {}
