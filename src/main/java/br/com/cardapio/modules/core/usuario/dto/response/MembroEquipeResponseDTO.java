package br.com.cardapio.modules.core.usuario.dto.response;

import br.com.cardapio.modules.core.usuario.enums.PapelEquipe;
import br.com.cardapio.modules.core.usuario.enums.StatusUsuario;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Membro da equipe do restaurante (nunca leva a senha).
 */
@Schema(description = "Membro da equipe do restaurante")
public record MembroEquipeResponseDTO(

        @JsonProperty("id")
        UUID id,

        @JsonProperty("nome")
        String nome,

        @JsonProperty("email")
        String email,

        @JsonProperty("papel")
        PapelEquipe papel,

        @JsonProperty("status")
        StatusUsuario status
) {}
