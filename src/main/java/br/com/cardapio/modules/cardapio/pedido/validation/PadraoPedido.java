package br.com.cardapio.modules.cardapio.pedido.validation;

/**
 * Limites do pedido de delivery, usados no DTO e repetidos no service (ADR 0010).
 */
public final class PadraoPedido {

    public static final int MAXIMO_ITENS = 30;
    public static final int QUANTIDADE_MAXIMA = 99;
    public static final int MAXIMO_ADICIONAIS_POR_ITEM = 20;
    public static final int MAXIMO_ESCOLHAS_POR_ITEM = 20;
    /** Tokens de pedido por consulta ou inscrição de push. */
    public static final int MAXIMO_TOKENS = 20;
    /** Navegadores que acompanham o mesmo pedido por push. */
    public static final int MAXIMO_INSCRICOES_POR_PEDIDO = 5;
    /** Pedidos RECEBIDO (ainda sem resposta do restaurante) permitidos por telefone. */
    public static final int MAXIMO_PEDIDOS_EM_ABERTO = 2;
    public static final int TAMANHO_MAXIMO_DETALHES = 500;
    public static final String REGEX_TELEFONE = "^\\d{10,11}$";
    public static final String REGEX_BASE64_URL = "^[A-Za-z0-9_-]+={0,2}$";

    private PadraoPedido() {
    }
}
