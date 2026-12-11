package br.com.cardapio.infrastructure.push;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;

/**
 * Envia Web Push (RFC 8030) com cifra {@code aes128gcm} (RFC 8291) e identificação VAPID (RFC 8292).
 * <p>
 * DECISÃO: JDK puro (KeyAgreement, Mac, Cipher) em vez de {@code nl.martijndwars:web-push} — a biblioteca arrasta
 * BouncyCastle jdk15on e httpasyncclient 4 para uma cifra de poucas linhas (alternativa descartada: a dependência).
 * </p>
 * Sem as chaves VAPID configuradas, o push fica desligado ({@link #isAtivo()}).
 */
@Slf4j
@Component
public class WebPushClient {

    private static final int TAMANHO_CHAVE_PUBLICA = 65;
    private static final int TAMANHO_CHAVE_PRIVADA = 32;
    private static final int TAMANHO_AUTH = 16;
    private static final int TAMANHO_SALT = 16;
    /** Registro único de 4096 bytes: o payload do pedido cabe sempre num só. */
    private static final int TAMANHO_REGISTRO = 4096;
    private static final int TAMANHO_TAG_GCM_BITS = 128;
    private static final byte DELIMITADOR_ULTIMO_REGISTRO = 0x02;
    private static final int TAMANHO_MAXIMO_ENDPOINT = 500;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Duration VALIDADE_VAPID = Duration.ofHours(12);
    private static final String TTL_SEGUNDOS = "86400";

    private final SecureRandom random = new SecureRandom();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(TIMEOUT)
            .build();

    private final String assunto;
    private String chavePublica;
    private ECPublicKey vapidPublica;
    private ECPrivateKey vapidPrivada;

    public WebPushClient(@Value("${api.push.vapid.publica:}") final String publica,
                         @Value("${api.push.vapid.privada:}") final String privada,
                         @Value("${api.push.vapid.assunto:}") final String assunto) {
        this.assunto = assunto;
        if (publica.isBlank() || privada.isBlank()) {
            return;
        }
        try {
            final byte[] publicaBytes = decodeBase64Url(publica);
            final byte[] privadaBytes = decodeBase64Url(privada);
            if (publicaBytes == null || privadaBytes == null || privadaBytes.length != TAMANHO_CHAVE_PRIVADA) {
                throw new IllegalArgumentException("formato");
            }
            this.vapidPublica = toChavePublica(publicaBytes);
            this.vapidPrivada = toChavePrivada(privadaBytes);
            this.chavePublica = Base64.getUrlEncoder().withoutPadding().encodeToString(publicaBytes);
            // Sem assunto válido o JWT sairia com "sub" vazio e o push da Apple recusa em silêncio: melhor ficar desligado.
            if (!assunto.startsWith("mailto:") && !assunto.startsWith("https://")) {
                throw new IllegalArgumentException("assunto");
            }
        } catch (final GeneralSecurityException | IllegalArgumentException exception) {
            log.warn("Configuração VAPID inválida (chaves ou assunto mailto:/https:): push desligado.");
            this.vapidPublica = null;
            this.vapidPrivada = null;
            this.chavePublica = null;
        }
    }

    public boolean isAtivo() {
        return vapidPublica != null && vapidPrivada != null;
    }

    /** Chave pública VAPID em base64url (ponto não comprimido), ou {@code null} com o push desligado. */
    public String getChavePublica() {
        return chavePublica;
    }

    /**
     * Só os serviços de push dos navegadores (https): a API nunca chama um endereço escolhido pelo cliente fora desta lista.
     */
    public static boolean isEndpointPermitido(final String endpoint) {
        if (endpoint == null || endpoint.length() > TAMANHO_MAXIMO_ENDPOINT) {
            return false;
        }
        try {
            final URI uri = new URI(endpoint);
            final String host = uri.getHost() == null ? null : uri.getHost().toLowerCase(Locale.ROOT);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                return false;
            }
            return host.equals("fcm.googleapis.com")
                    || host.equals("web.push.apple.com")
                    || host.endsWith(".push.services.mozilla.com")
                    || host.endsWith(".notify.windows.com");
        } catch (final URISyntaxException exception) {
            return false;
        }
    }

    /** Base64url com ou sem padding; {@code null} se o texto não for base64url. */
    public static byte[] decodeBase64Url(final String valor) {
        try {
            return Base64.getUrlDecoder().decode(valor.replaceAll("=+$", ""));
        } catch (final IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * Envia o payload cifrado. Falha de rede ou resposta inesperada vira {@code FALHOU}; nunca lança.
     */
    public ResultadoEnvioPush enviar(final String endpoint, final String p256dh, final String auth, final byte[] payload) {
        if (!isAtivo() || !isEndpointPermitido(endpoint)) {
            return ResultadoEnvioPush.FALHOU;
        }
        final URI uri = URI.create(endpoint);
        final String host = uri.getHost();
        try {
            final byte[] uaPublica = decodeBase64Url(p256dh);
            final byte[] authSecret = decodeBase64Url(auth);
            if (uaPublica == null || authSecret == null) {
                return ResultadoEnvioPush.FALHOU;
            }
            final KeyPairGenerator gerador = KeyPairGenerator.getInstance("EC");
            gerador.initialize(new ECGenParameterSpec("secp256r1"));
            final byte[] salt = new byte[TAMANHO_SALT];
            random.nextBytes(salt);
            final byte[] corpo = cifrar(payload, uaPublica, authSecret, gerador.generateKeyPair(), salt);

            final HttpRequest requisicao = HttpRequest.newBuilder(uri)
                    .timeout(TIMEOUT)
                    .header("Authorization", autorizacao(uri))
                    .header("TTL", TTL_SEGUNDOS)
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("Urgency", "high")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(corpo))
                    .build();

            final int status = httpClient.send(requisicao, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 200 || status == 201 || status == 202) {
                return ResultadoEnvioPush.ENVIADO;
            }
            if (status == 404 || status == 410) {
                return ResultadoEnvioPush.EXPIRADO;
            }
            log.warn("Push recusado por {}: status {}.", host, status);
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Envio de push para {} interrompido.", host);
        } catch (final Exception exception) {
            // A mensagem da exceção pode conter o endpoint inteiro (credencial do navegador): só o host e o tipo vão ao log.
            log.warn("Falha ao enviar push para {}: {}.", host, exception.getClass().getSimpleName());
        }
        return ResultadoEnvioPush.FALHOU;
    }

    /** Header {@code Authorization} do VAPID (RFC 8292): JWT ES256 para o host do endpoint e a chave pública do servidor. */
    String autorizacao(final URI endpoint) {
        final String jwt = JWT.create()
                .withAudience("https://" + endpoint.getHost().toLowerCase(Locale.ROOT))
                .withExpiresAt(Instant.now().plus(VALIDADE_VAPID))
                .withSubject(assunto)
                .sign(Algorithm.ECDSA256(vapidPublica, vapidPrivada));
        return "vapid t=" + jwt + ", k=" + chavePublica;
    }

    /**
     * Cifra {@code aes128gcm} de um registro só (RFC 8291 §3.3-3.4): cabeçalho (salt, tamanho do registro, chave
     * pública efêmera) seguido do payload + delimitador 0x02, cifrado em AES-128-GCM.
     */
    byte[] cifrar(final byte[] payload, final byte[] uaPublica, final byte[] authSecret, final KeyPair efemera,
                  final byte[] salt) throws GeneralSecurityException {
        if (payload.length > TAMANHO_REGISTRO - 17) {
            throw new IllegalArgumentException("Payload maior que um registro.");
        }
        if (uaPublica.length != TAMANHO_CHAVE_PUBLICA || authSecret.length != TAMANHO_AUTH) {
            throw new IllegalArgumentException("Chaves do navegador inválidas.");
        }
        final byte[] asPublica = toBytesNaoComprimido((ECPublicKey) efemera.getPublic());

        final KeyAgreement acordo = KeyAgreement.getInstance("ECDH");
        acordo.init(efemera.getPrivate());
        acordo.doPhase(toChavePublica(uaPublica), true);
        final byte[] segredoEcdh = acordo.generateSecret();

        final byte[] prkChave = hmac(authSecret, segredoEcdh);
        final byte[] ikm = hkdfExpand(prkChave, concat("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), uaPublica, asPublica), 32);
        final byte[] prk = hmac(salt, ikm);
        final byte[] chave = hkdfExpand(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        final byte[] nonce = hkdfExpand(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        final Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(chave, "AES"), new GCMParameterSpec(TAMANHO_TAG_GCM_BITS, nonce));
        final byte[] cifrado = cifra.doFinal(concat(payload, new byte[]{DELIMITADOR_ULTIMO_REGISTRO}));

        final ByteArrayOutputStream saida = new ByteArrayOutputStream();
        saida.writeBytes(salt);
        saida.writeBytes(ByteBuffer.allocate(4).putInt(TAMANHO_REGISTRO).array());
        saida.write(asPublica.length);
        saida.writeBytes(asPublica);
        saida.writeBytes(cifrado);
        return saida.toByteArray();
    }

    static ECPublicKey toChavePublica(final byte[] naoComprimida) throws GeneralSecurityException {
        if (naoComprimida.length != TAMANHO_CHAVE_PUBLICA || naoComprimida[0] != 0x04) {
            throw new IllegalArgumentException("Ponto EC inválido.");
        }
        final ECPoint ponto = new ECPoint(
                new BigInteger(1, Arrays.copyOfRange(naoComprimida, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(naoComprimida, 33, 65)));
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(ponto, curva()));
    }

    static ECPrivateKey toChavePrivada(final byte[] escalar) throws GeneralSecurityException {
        return (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, escalar), curva()));
    }

    private static ECParameterSpec curva() throws GeneralSecurityException {
        final AlgorithmParameters parametros = AlgorithmParameters.getInstance("EC");
        parametros.init(new ECGenParameterSpec("secp256r1"));
        return parametros.getParameterSpec(ECParameterSpec.class);
    }

    private static byte[] toBytesNaoComprimido(final ECPublicKey chave) {
        final byte[] bytes = new byte[TAMANHO_CHAVE_PUBLICA];
        bytes[0] = 0x04;
        copiarSemSinal(chave.getW().getAffineX(), bytes, 1);
        copiarSemSinal(chave.getW().getAffineY(), bytes, 33);
        return bytes;
    }

    /** Escreve o inteiro em 32 bytes, com zeros à esquerda (BigInteger pode devolver 31 ou 33 bytes). */
    private static void copiarSemSinal(final BigInteger valor, final byte[] destino, final int posicao) {
        final byte[] bytes = valor.toByteArray();
        final int tamanho = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - tamanho, destino, posicao + 32 - tamanho, tamanho);
    }

    /** HKDF-Expand (RFC 5869) de até 32 bytes: um único bloco T(1). */
    private static byte[] hkdfExpand(final byte[] prk, final byte[] info, final int tamanho) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(prk, concat(info, new byte[]{0x01})), tamanho);
    }

    private static byte[] hmac(final byte[] chave, final byte[] dados) throws GeneralSecurityException {
        final Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(chave, "HmacSHA256"));
        return mac.doFinal(dados);
    }

    private static byte[] concat(final byte[]... partes) {
        final ByteArrayOutputStream saida = new ByteArrayOutputStream();
        for (final byte[] parte : partes) {
            saida.writeBytes(parte);
        }
        return saida.toByteArray();
    }
}
