package br.com.cardapio.modules.cardapio.pedido.listener;

import br.com.cardapio.infrastructure.push.ResultadoEnvioPush;
import br.com.cardapio.infrastructure.push.WebPushClient;
import br.com.cardapio.modules.cardapio.pedido.event.PedidoAtualizadoEvent;
import br.com.cardapio.modules.cardapio.pedido.model.PedidoInscricaoPush;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoInscricaoPushRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Avisa por push os navegadores inscritos no pedido, depois do commit da mudança de status e fora da requisição
 * (o push é efeito secundário: nenhuma falha aqui desfaz ou atrasa o pedido). Inscrição expirada é apagada.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PedidoAtualizadoListener {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final IPedidoInscricaoPushRepository inscricaoPushRepository;
    private final WebPushClient webPushClient;

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPedidoAtualizado(final PedidoAtualizadoEvent event) {
        if (!webPushClient.isAtivo()) {
            return;
        }
        try {
            final byte[] payload = OBJECT_MAPPER.writeValueAsString(
                    Map.of("titulo", event.titulo(), "corpo", event.corpo(), "url", event.url())).getBytes(StandardCharsets.UTF_8);
            for (final PedidoInscricaoPush inscricao : inscricaoPushRepository.findByPedidoId(event.pedidoId())) {
                final ResultadoEnvioPush resultado = webPushClient.enviar(
                        inscricao.getEndpoint(), inscricao.getP256dh(), inscricao.getAuth(), payload);
                if (resultado == ResultadoEnvioPush.EXPIRADO) {
                    inscricaoPushRepository.delete(inscricao);
                }
            }
        } catch (final Exception exception) {
            log.warn("Falha ao avisar o pedido {} por push: {}.", event.pedidoId(), exception.getClass().getSimpleName());
        }
    }
}
