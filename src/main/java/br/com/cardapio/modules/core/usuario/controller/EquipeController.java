package br.com.cardapio.modules.core.usuario.controller;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.util.ResultError;
import br.com.cardapio.modules.core.usuario.dto.request.MembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.request.StatusMembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.response.MembroEquipeResponseDTO;
import br.com.cardapio.modules.core.usuario.service.IEquipeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Equipe (funcionários e entregadores) do restaurante do gestor logado.
 */
@RestController
@RequestMapping("/api/v1/core/usuarios/equipe")
@Tag(name = "Equipe", description = "Funcionários e entregadores do restaurante")
@RequiredArgsConstructor
public class EquipeController {

    private final IEquipeService equipeService;

    /**
     * Rota: GET /api/v1/core/usuarios/equipe
     */
    @Operation(summary = "Listar equipe", description = "Funcionários e entregadores do restaurante do gestor, por nome.")
    @ApiResponse(responseCode = "200", description = "Equipe recuperada",
            content = @Content(schema = @Schema(implementation = MembroEquipeResponseDTO.class)))
    @PreAuthorize("hasAuthority('CORE_RESTAURANTE_ATUALIZAR_PROPRIO')")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> findEquipe(@Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        return ResponseEntity.ok(equipeService.findEquipe(usuarioLogado));
    }

    /**
     * Rota: POST /api/v1/core/usuarios/equipe/membro
     */
    @Operation(summary = "Cadastrar membro", description = "Cria a conta de um funcionário ou entregador do restaurante.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Membro criado",
                    content = @Content(schema = @Schema(implementation = MembroEquipeResponseDTO.class))),
            @ApiResponse(responseCode = "409", description = "E-mail já utilizado"),
            @ApiResponse(responseCode = "422", description = "Dados de entrada inválidos")
    })
    @PreAuthorize("hasAuthority('CORE_RESTAURANTE_ATUALIZAR_PROPRIO')")
    @PostMapping(value = "/membro", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> saveMembro(@RequestBody @Valid final MembroEquipeRequestDTO dto,
                                        final BindingResult result,
                                        @Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(equipeService.saveMembro(usuarioLogado, dto));
    }

    /**
     * Rota: PUT /api/v1/core/usuarios/equipe/membro/{id}/status
     */
    @Operation(summary = "Ativar ou desativar membro", description = "Desativado, o membro perde o acesso na hora.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Status atualizado",
                    content = @Content(schema = @Schema(implementation = MembroEquipeResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Membro não encontrado"),
            @ApiResponse(responseCode = "422", description = "Dados de entrada inválidos")
    })
    @PreAuthorize("hasAuthority('CORE_RESTAURANTE_ATUALIZAR_PROPRIO')")
    @PutMapping(value = "/membro/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> updateStatusMembro(@PathVariable final UUID id,
                                                @RequestBody @Valid final StatusMembroEquipeRequestDTO dto,
                                                final BindingResult result,
                                                @Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        return ResponseEntity.ok(equipeService.updateStatusMembro(usuarioLogado, id, dto));
    }

    /**
     * Rota: DELETE /api/v1/core/usuarios/equipe/membro/{id}
     */
    @Operation(summary = "Excluir membro", description = "Apaga a conta do membro; os pedidos dele ficam sem entregador.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Membro excluído"),
            @ApiResponse(responseCode = "404", description = "Membro não encontrado")
    })
    @PreAuthorize("hasAuthority('CORE_RESTAURANTE_ATUALIZAR_PROPRIO')")
    @DeleteMapping("/membro/{id}")
    public ResponseEntity<?> deleteMembro(@PathVariable final UUID id,
                                          @Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        equipeService.deleteMembro(usuarioLogado, id);
        return ResponseEntity.noContent().build();
    }
}
