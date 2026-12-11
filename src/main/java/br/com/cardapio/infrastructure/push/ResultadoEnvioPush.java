package br.com.cardapio.infrastructure.push;

/**
 * Resultado do envio de um push: {@code EXPIRADO} (404/410) pede que a inscrição seja apagada.
 */
public enum ResultadoEnvioPush {
    ENVIADO,
    EXPIRADO,
    FALHOU
}
