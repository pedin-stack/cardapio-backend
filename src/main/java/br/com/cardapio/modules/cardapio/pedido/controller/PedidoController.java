package br.com.cardapio.modules.cardapio.pedido.controller;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.util.ResultError;
import br.com.cardapio.modules.cardapio.pedido.dto.request.EntregadorPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.StatusPedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.EntregadorResponseDTO;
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
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
 * Pedidos no painel do restaurante (gestor e funcionário). O restaurante vem sempre da sessão.
 */
@RestController
@RequestMapping("/api/v1/cardapio/pedidos")
@Tag(name = "Pedido", description = "Pedidos de delivery no painel do restaurante")
@RequiredArgsConstructor
public class PedidoController {

    private final IPedidoService pedidoService;

    /**
     * Rota: GET /api/v1/cardapio/pedidos/ativos
     */
    @Operation(summary = "Listar pedidos ativos", description = "Pedidos em andamento, do mais antigo ao mais novo.")
    @ApiResponse(responseCode = "200", description = "Pedidos recuperados")
    @PreAuthorize("hasAuthority('CARDAPIO_PEDIDO_VISUALIZAR_PROPRIOS')")
    @GetMapping(value = "/ativos", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> findPedidosAtivos(@Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        return ResponseEntity.ok(pedidoService.findPedidosAtivos(usuarioLogado));
    }

    /**
     * Rota: GET /api/v1/cardapio/pedidos?page&size
     */
    @Operation(summary = "Listar pedidos concluídos", description = "Pedidos entregues e cancelados, os mais novos primeiro.")
    @ApiResponse(responseCode = "200", description = "Página recuperada com sucesso")
    @PreAuthorize("hasAuthority('CARDAPIO_PEDIDO_VISUALIZAR_PROPRIOS')")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> findPedidosConcluidos(@PageableDefault(size = 10) final Pageable pageable,
                                                   @Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        return ResponseEntity.ok(pedidoService.findPedidosConcluidos(usuarioLogado, pageable));
    }

    /**
     * Rota: PUT /api/v1/cardapio/pedidos/pedido/{id}/status
     */
    @Operation(summary = "Mudar status do pedido", description = "Pedir o status atual não tem efeito.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido atualizado",
                    content = @Content(schema = @Schema(implementation = PedidoResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado"),
            @ApiResponse(responseCode = "409", description = "Transição inválida"),
            @ApiResponse(responseCode = "422", description = "Dados de entrada inválidos")
    })
    @PreAuthorize("hasAuthority('CARDAPIO_PEDIDO_ATUALIZAR')")
    @PutMapping(value = "/pedido/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> updateStatus(@PathVariable final UUID id,
                                          @RequestBody @Valid final StatusPedidoRequestDTO dto,
                                          final BindingResult result,
                                          @Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        return ResponseEntity.ok(pedidoService.updateStatus(usuarioLogado, id, dto));
    }

    /**
     * Rota: PUT /api/v1/cardapio/pedidos/pedido/{id}/entregador
     */
    @Operation(summary = "Atribuir entregador", description = "Entregador nulo tira o entregador atual.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido atualizado",
                    content = @Content(schema = @Schema(implementation = PedidoResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado"),
            @ApiResponse(responseCode = "409", description = "Pedido já encerrado"),
            @ApiResponse(responseCode = "422", description = "Entregador inválido")
    })
    @PreAuthorize("hasAuthority('CARDAPIO_PEDIDO_ATUALIZAR')")
    @PutMapping(value = "/pedido/{id}/entregador", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> updateEntregador(@PathVariable final UUID id,
                                              @RequestBody @Valid final EntregadorPedidoRequestDTO dto,
                                              final BindingResult result,
                                              @Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        return ResponseEntity.ok(pedidoService.updateEntregador(usuarioLogado, id, dto));
    }

    /**
     * Rota: GET /api/v1/cardapio/pedidos/entregadores
     */
    @Operation(summary = "Listar entregadores", description = "Entregadores ativos do restaurante, por nome.")
    @ApiResponse(responseCode = "200", description = "Entregadores recuperados",
            content = @Content(schema = @Schema(implementation = EntregadorResponseDTO.class)))
    @PreAuthorize("hasAuthority('CARDAPIO_PEDIDO_ATUALIZAR')")
    @GetMapping(value = "/entregadores", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> findEntregadores(@Parameter(hidden = true) @AuthenticationPrincipal final UsuarioUserDetailsDTO usuarioLogado) {
        return ResponseEntity.ok(pedidoService.findEntregadores(usuarioLogado));
    }
}
