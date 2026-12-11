package br.com.cardapio.modules.cardapio.pedido.controller;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.util.ResultError;
import br.com.cardapio.modules.cardapio.pedido.dto.request.StatusPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.service.IPedidoService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Entregas atribuídas ao entregador logado.
 */
@RestController
@RequestMapping("/api/v1/cardapio/entregas")
@Tag(name = "Entrega", description = "Entregas do entregador")
@RequiredArgsConstructor
public class EntregaController {

    private final IPedidoService pedidoService;

    /**
     * Rota: GET /api/v1/cardapio/entregas
     */
    @Operation(summary = "Listar minhas entregas", description = "Pedidos do entregador em PRONTO ou A_CAMINHO, do mais antigo ao mais novo.")
    @ApiResponse(responseCode = "200", description = "Entregas recuperadas")
    @PreAuthorize("hasAuthority('CARDAPIO_ENTREGA_VISUALIZAR_PROPRIAS')")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> findEntregas(@Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        return ResponseEntity.ok(pedidoService.findEntregas(usuarioLogado));
    }

    /**
     * Rota: PUT /api/v1/cardapio/entregas/entrega/{pedidoId}/status
     */
    @Operation(summary = "Atualizar minha entrega", description = "O entregador só marca A_CAMINHO ou ENTREGUE, e só nas entregas dele.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Entrega atualizada",
                    content = @Content(schema = @Schema(implementation = PedidoResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Entrega não encontrada"),
            @ApiResponse(responseCode = "409", description = "Transição inválida"),
            @ApiResponse(responseCode = "422", description = "Dados de entrada inválidos")
    })
    @PreAuthorize("hasAuthority('CARDAPIO_ENTREGA_ATUALIZAR')")
    @PutMapping(value = "/entrega/{pedidoId}/status", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> updateStatusEntrega(@PathVariable final UUID pedidoId,
                                                 @RequestBody @Valid final StatusPedidoRequestDTO dto,
                                                 final BindingResult result,
                                                 @Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        return ResponseEntity.ok(pedidoService.updateStatusEntrega(usuarioLogado, pedidoId, dto));
    }
}
