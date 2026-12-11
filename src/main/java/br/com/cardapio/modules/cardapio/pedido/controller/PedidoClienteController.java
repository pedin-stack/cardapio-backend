package br.com.cardapio.modules.cardapio.pedido.controller;

import br.com.cardapio.infrastructure.util.ResultError;
import br.com.cardapio.modules.cardapio.pedido.dto.request.ConsultaPedidosRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.InscricaoPushRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoClienteResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoCriadoResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.service.IPedidoClienteService;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Pedidos de delivery no cardápio público: fazer o pedido, acompanhá-lo e ativar os avisos por push.
 */
@RestController
@RequestMapping("/api/v1/cardapio/restaurantes/restaurante/{slug}/pedidos")
@Tag(name = "Pedido (cliente)", description = "Pedidos de delivery feitos no cardápio público")
@RequiredArgsConstructor
public class PedidoClienteController {

    private final IPedidoClienteService pedidoClienteService;

    /**
     * Rota pública: POST /api/v1/cardapio/restaurantes/restaurante/{slug}/pedidos/pedido
     */
    @Operation(summary = "Fazer pedido", description = "Os valores são calculados no servidor. O token do cliente (X-Cliente-Token) é opcional.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Pedido criado",
                    content = @Content(schema = @Schema(implementation = PedidoCriadoResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Restaurante indisponível ou item inexistente"),
            @ApiResponse(responseCode = "409", description = "Delivery desligado"),
            @ApiResponse(responseCode = "422", description = "Dados inválidos, escolha faltando, adicional indisponível ou troco insuficiente"),
            @ApiResponse(responseCode = "429", description = "Já existem pedidos aguardando o restaurante")
    })
    @PreAuthorize("permitAll()")
    @PostMapping(value = "/pedido", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> savePedido(@PathVariable final String slug,
                                        @RequestBody @Valid final PedidoRequestDTO dto,
                                        final BindingResult result,
                                        @RequestHeader(value = "X-Cliente-Token", required = false) final String tokenCliente) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoClienteService.savePedido(slug, dto, tokenCliente));
    }

    /**
     * Rota pública: POST /api/v1/cardapio/restaurantes/restaurante/{slug}/pedidos/consultas
     */
    @Operation(summary = "Consultar pedidos", description = "Pedidos dos tokens guardados no navegador, do mais novo ao mais antigo.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedidos recuperados",
                    content = @Content(schema = @Schema(implementation = PedidoClienteResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Restaurante indisponível"),
            @ApiResponse(responseCode = "422", description = "Dados de entrada inválidos")
    })
    @PreAuthorize("permitAll()")
    @PostMapping(value = "/consultas", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> findPedidos(@PathVariable final String slug,
                                         @RequestBody @Valid final ConsultaPedidosRequestDTO dto,
                                         final BindingResult result) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        return ResponseEntity.ok(pedidoClienteService.findPedidos(slug, dto));
    }

    /**
     * Rota pública: POST /api/v1/cardapio/restaurantes/restaurante/{slug}/pedidos/inscricoes-push
     */
    @Operation(summary = "Ativar avisos por push", description = "Liga o navegador ao push dos pedidos informados.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Inscrição registrada"),
            @ApiResponse(responseCode = "404", description = "Restaurante indisponível"),
            @ApiResponse(responseCode = "422", description = "Inscrição inválida")
    })
    @PreAuthorize("permitAll()")
    @PostMapping(value = "/inscricoes-push", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> saveInscricaoPush(@PathVariable final String slug,
                                               @RequestBody @Valid final InscricaoPushRequestDTO dto,
                                               final BindingResult result) {
        if (result.hasErrors()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ResultError.getResultErrors(result));
        }
        pedidoClienteService.saveInscricaoPush(slug, dto);
        return ResponseEntity.noContent().build();
    }
}
