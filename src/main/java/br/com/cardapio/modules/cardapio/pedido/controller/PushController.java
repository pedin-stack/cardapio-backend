package br.com.cardapio.modules.cardapio.pedido.controller;

import br.com.cardapio.modules.cardapio.pedido.dto.response.ChavePushResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.service.IPedidoClienteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chave pública do push, que o navegador precisa para se inscrever.
 */
@RestController
@RequestMapping("/api/v1/cardapio/push")
@Tag(name = "Push", description = "Avisos por push dos pedidos")
@RequiredArgsConstructor
public class PushController {

    private final IPedidoClienteService pedidoClienteService;

    /**
     * Rota pública: GET /api/v1/cardapio/push/chave-publica
     */
    @Operation(summary = "Chave pública do push", description = "204 quando o push está desligado no servidor.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Chave recuperada",
                    content = @Content(schema = @Schema(implementation = ChavePushResponseDTO.class))),
            @ApiResponse(responseCode = "204", description = "Push desligado")
    })
    @PreAuthorize("permitAll()")
    @GetMapping(value = "/chave-publica", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> findChavePublica() {
        return pedidoClienteService.findChavePush()
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
