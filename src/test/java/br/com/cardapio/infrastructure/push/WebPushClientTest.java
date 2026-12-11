package br.com.cardapio.infrastructure.push;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class WebPushClientTest {

    // Vetor do RFC 8291, seção 5 e apêndice A.
    private static final String PLAINTEXT = "When I grow up, I want to be a watermelon";
    private static final String AUTH_SECRET = "BTBZMqHH6r4Tts7J_aSIgg";
    private static final String UA_PUBLICA = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AS_PUBLICA = "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    private static final String AS_PRIVADA = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    private static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
    private static final String CORPO_ESPERADO = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml"
            + "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT"
            + "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    private final WebPushClient client = new WebPushClient("", "", "");

    private static byte[] b64(final String valor) {
        return Base64.getUrlDecoder().decode(valor);
    }

    @Test
    @DisplayName("A cifra aes128gcm reproduz, byte a byte, o exemplo do RFC 8291")
    void cifrar_VetorDoRfc8291_ReproduzOCorpoEsperado() throws Exception {
        final KeyPair efemera = new KeyPair(WebPushClient.toChavePublica(b64(AS_PUBLICA)), WebPushClient.toChavePrivada(b64(AS_PRIVADA)));

        final byte[] corpo = client.cifrar(PLAINTEXT.getBytes(StandardCharsets.UTF_8), b64(UA_PUBLICA), b64(AUTH_SECRET), efemera, b64(SALT));

        assertThat(corpo).isEqualTo(b64(CORPO_ESPERADO));
    }

    @Test
    @DisplayName("Sem chaves VAPID o push fica desligado e o envio falha sem rede")
    void enviar_SemChaves_FalhaSemChamarARede() {
        assertThat(client.isAtivo()).isFalse();
        assertThat(client.getChavePublica()).isNull();
        assertThat(client.enviar("https://fcm.googleapis.com/fcm/send/x", UA_PUBLICA, AUTH_SECRET, new byte[0]))
                .isEqualTo(ResultadoEnvioPush.FALHOU);
    }

    @Test
    @DisplayName("Chaves VAPID válidas ligam o push e a chave pública sai em base64url")
    void construtor_ChavesValidas_LigaOPush() {
        final WebPushClient ativo = new WebPushClient(AS_PUBLICA, AS_PRIVADA, "mailto:contato@cardapio.dev");

        assertThat(ativo.isAtivo()).isTrue();
        assertThat(ativo.getChavePublica()).isEqualTo(AS_PUBLICA);
    }

    @Test
    @DisplayName("Sem assunto mailto: ou https:// o push fica desligado, mesmo com as chaves")
    void construtor_AssuntoInvalido_DesligaOPush() {
        assertThat(new WebPushClient(AS_PUBLICA, AS_PRIVADA, "").isAtivo()).isFalse();
        assertThat(new WebPushClient(AS_PUBLICA, AS_PRIVADA, "contato@cardapio.dev").isAtivo()).isFalse();
        assertThat(new WebPushClient(AS_PUBLICA, AS_PRIVADA, "https://cardapio.dev").isAtivo()).isTrue();
    }

    @Test
    @DisplayName("O header VAPID leva um JWT ES256 verificável com a chave pública, para o host do endpoint")
    void autorizacao_Vapid_JwtVerificavelComClaimsEsperadas() throws Exception {
        final WebPushClient ativo = new WebPushClient(AS_PUBLICA, AS_PRIVADA, "mailto:contato@cardapio.dev");

        final String header = ativo.autorizacao(URI.create("https://fcm.googleapis.com/fcm/send/abc"));

        assertThat(header).startsWith("vapid t=").endsWith(", k=" + AS_PUBLICA);
        final String jwt = header.substring("vapid t=".length(), header.indexOf(", k="));
        final DecodedJWT decodificado = JWT.require(Algorithm.ECDSA256(WebPushClient.toChavePublica(b64(AS_PUBLICA)), null))
                .build().verify(jwt);
        assertThat(decodificado.getAudience()).containsExactly("https://fcm.googleapis.com");
        assertThat(decodificado.getSubject()).isEqualTo("mailto:contato@cardapio.dev");
        assertThat(decodificado.getExpiresAtAsInstant()).isBefore(Instant.now().plus(Duration.ofHours(24)));
    }

    @Test
    @DisplayName("A audiência do VAPID é a origem em minúsculas, sem a porta 443 explícita")
    void autorizacao_PortaExplicitaEHostEmMaiusculas_AudienciaSemPortaEmMinusculas() {
        final WebPushClient ativo = new WebPushClient(AS_PUBLICA, AS_PRIVADA, "mailto:contato@cardapio.dev");

        final String header = ativo.autorizacao(URI.create("https://FCM.googleapis.com:443/fcm/send/abc"));

        final String jwt = header.substring("vapid t=".length(), header.indexOf(", k="));
        assertThat(JWT.decode(jwt).getAudience()).containsExactly("https://fcm.googleapis.com");
    }

    @Test
    @DisplayName("Só endpoints https dos serviços de push dos navegadores são permitidos")
    void isEndpointPermitido_Variados_AceitaSoServicosDePush() {
        assertThat(WebPushClient.isEndpointPermitido("https://fcm.googleapis.com/fcm/send/abc")).isTrue();
        assertThat(WebPushClient.isEndpointPermitido("https://updates.push.services.mozilla.com/wpush/v2/abc")).isTrue();
        assertThat(WebPushClient.isEndpointPermitido("https://web.push.apple.com/abc")).isTrue();
        assertThat(WebPushClient.isEndpointPermitido("https://wns2-par02p.notify.windows.com/w/?token=abc")).isTrue();

        assertThat(WebPushClient.isEndpointPermitido("http://fcm.googleapis.com/fcm/send/abc")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://localhost/abc")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://10.0.0.5/abc")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://169.254.169.254/latest")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://fcm.googleapis.com.evil.com/abc")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://evil.com/fcm.googleapis.com")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://" + "a".repeat(500) + ".notify.windows.com")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido(null)).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://fcm.googleapis.com:6379/x")).isFalse();
        assertThat(WebPushClient.isEndpointPermitido("https://fcm.googleapis.com:443/x")).isTrue();
        assertThat(WebPushClient.isEndpointPermitido("https://usuario@fcm.googleapis.com/x")).isFalse();
    }
}
