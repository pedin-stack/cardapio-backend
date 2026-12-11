package br.com.cardapio.modules.core.usuario.dto.request;

import br.com.cardapio.modules.core.usuario.enums.StatusUsuario;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Ativa ou desativa o acesso de um membro da equipe.
 */
@Schema(description = "Status do membro da equipe")
public record StatusMembroEquipeRequestDTO(

        @Schema(description = "ATIVO ou INATIVO", example = "INATIVO")
        @JsonProperty("status")
        @NotNull(message = "Informe o status.")
        StatusUsuario status
) {}
