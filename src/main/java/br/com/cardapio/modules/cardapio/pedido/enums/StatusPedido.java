package br.com.cardapio.modules.cardapio.pedido.enums;

import lombok.Getter;

/**
 * Etapas do pedido de delivery, com o rótulo do painel e a mensagem que o cliente recebe a cada etapa.
 * <p>
 * Fluxo: RECEBIDO → EM_PREPARO → PRONTO → A_CAMINHO → ENTREGUE; CANCELADO sai de RECEBIDO, EM_PREPARO ou PRONTO.
 * </p>
 */
@Getter
public enum StatusPedido {
    RECEBIDO("Novo", "Recebemos seu pedido #%d. Avisamos por aqui assim que o restaurante aceitar."),
    EM_PREPARO("Em preparo", "Pedido aceito! Já estamos preparando."),
    PRONTO("Pronto", "Seu pedido está pronto e aguarda o entregador."),
    A_CAMINHO("A caminho", "Seu pedido saiu para entrega."),
    ENTREGUE("Entregue", "Pedido entregue. Bom apetite!"),
    CANCELADO("Cancelado", "Seu pedido foi cancelado pelo restaurante. Dúvidas? Fale com ele pelo WhatsApp.");

    private final String rotulo;
    /** Formato da mensagem ao cliente; só RECEBIDO usa {@code %d} (o número do pedido). */
    private final String mensagem;

    StatusPedido(final String rotulo, final String mensagem) {
        this.rotulo = rotulo;
        this.mensagem = mensagem;
    }

    /** Mensagem ao cliente para este status. */
    public String textoPara(final long numero) {
        return mensagem.formatted(numero);
    }

    /** ENTREGUE e CANCELADO encerram o pedido. */
    public boolean isFinal() {
        return this == ENTREGUE || this == CANCELADO;
    }

    /** Transições permitidas do fluxo (a regra de quem pode pedir cada uma fica no service). */
    public boolean podeIrPara(final StatusPedido destino) {
        return switch (this) {
            case RECEBIDO -> destino == EM_PREPARO || destino == CANCELADO;
            case EM_PREPARO -> destino == PRONTO || destino == CANCELADO;
            case PRONTO -> destino == A_CAMINHO || destino == CANCELADO;
            case A_CAMINHO -> destino == ENTREGUE;
            case ENTREGUE, CANCELADO -> false;
        };
    }
}
