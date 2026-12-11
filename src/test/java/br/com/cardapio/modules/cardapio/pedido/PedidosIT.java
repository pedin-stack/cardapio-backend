package br.com.cardapio.modules.cardapio.pedido;

import br.com.cardapio.modules.cardapio.itemcardapio.model.ItemCardapio;
import br.com.cardapio.modules.cardapio.itemcardapio.repository.IItemCardapioRepository;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoItemRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoCriadoResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.enums.FormaPagamento;
import br.com.cardapio.modules.cardapio.pedido.model.PedidoInscricaoPush;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoInscricaoPushRepository;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoRepository;
import br.com.cardapio.modules.cardapio.pedido.service.IPedidoClienteService;
import br.com.cardapio.modules.core.restaurante.model.Restaurante;
import br.com.cardapio.modules.core.restaurante.repository.IRestauranteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sobe o contexto contra um PostgreSQL real: aplica as migrations do delivery, valida o mapeamento dos pedidos
 * (ddl-auto=validate) e confere a numeração sequencial por restaurante.
 */
@SpringBootTest(properties = {
        "api.security.token.secret=segredo-de-teste",
        "app.supabase.url=http://localhost",
        "app.supabase.service-key=chave-de-teste",
        "spring.cache.type=none"
})
@Testcontainers
class PedidosIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasource(final DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private IRestauranteRepository restauranteRepository;
    @Autowired
    private IItemCardapioRepository itemCardapioRepository;
    @Autowired
    private IPedidoClienteService pedidoClienteService;

    private static PedidoRequestDTO pedido(final ItemCardapio item, final String telefone) {
        return new PedidoRequestDTO(List.of(new PedidoItemRequestDTO(item.getId(), 1, null, null)), "Maria", telefone, null,
                "Rua A, 1", "Centro", null, new BigDecimal("-12.5"), new BigDecimal("-38.5"), FormaPagamento.PIX, null, null);
    }

    @Autowired
    private IPedidoRepository pedidoRepository;
    @Autowired
    private IPedidoInscricaoPushRepository inscricaoPushRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("O upsert nativo da inscrição de push mantém uma linha só e guarda as chaves da última chamada")
    void upsertInscricao_MesmoPedidoEEndpoint_AtualizaAsChaves() {
        final Restaurante restaurante = new Restaurante();
        restaurante.setNome("Café");
        restaurante.setSlug("cafe-" + UUID.randomUUID().toString().substring(0, 8));
        restaurante.setDeliveryAtivo(true);
        final Restaurante salvo = restauranteRepository.save(restaurante);
        final ItemCardapio item = new ItemCardapio();
        item.setNome("Café");
        item.setValor(new BigDecimal("10.00"));
        item.setRestaurante(salvo);
        final PedidoCriadoResponseDTO criado = pedidoClienteService.savePedido(
                salvo.getSlug(), pedido(itemCardapioRepository.save(item), "74999990003"), null);
        final String endpoint = "https://fcm.googleapis.com/fcm/send/abc";
        final TransactionTemplate transacao = new TransactionTemplate(transactionManager);

        transacao.executeWithoutResult(status -> {
            inscricaoPushRepository.upsertInscricao(UUID.randomUUID(), criado.id(), endpoint, "chave-1", "auth-1", LocalDateTime.now());
            inscricaoPushRepository.upsertInscricao(UUID.randomUUID(), criado.id(), endpoint, "chave-2", "auth-2", LocalDateTime.now());
        });

        final List<PedidoInscricaoPush> inscricoes = inscricaoPushRepository.findByPedidoId(criado.id());
        assertThat(inscricoes).hasSize(1);
        assertThat(inscricoes.get(0).getP256dh()).isEqualTo("chave-2");
        assertThat(inscricoes.get(0).getAuth()).isEqualTo("auth-2");

        // A consulta com FOR UPDATE (usada nas mutações de status) executa dentro de uma transação.
        final boolean achou = Boolean.TRUE.equals(transacao.execute(status ->
                pedidoRepository.findByIdAndRestauranteId(criado.id(), salvo.getId()).isPresent()));
        assertThat(achou).isTrue();
    }

    @Test
    @DisplayName("Dois pedidos seguidos no mesmo restaurante recebem os números 1 e 2, mesmo depois de salvar o restaurante")
    void savePedido_DoisPedidosSeguidos_NumeramSequencialmente() {
        final Restaurante restaurante = new Restaurante();
        restaurante.setNome("Café");
        restaurante.setSlug("cafe-" + UUID.randomUUID().toString().substring(0, 8));
        restaurante.setDeliveryAtivo(true);
        restaurante.setTaxaEntrega(new BigDecimal("4.00"));
        final Restaurante salvo = restauranteRepository.save(restaurante);
        final ItemCardapio item = new ItemCardapio();
        item.setNome("Café");
        item.setValor(new BigDecimal("10.00"));
        item.setRestaurante(salvo);
        final ItemCardapio itemSalvo = itemCardapioRepository.save(item);

        final PedidoCriadoResponseDTO primeiro = pedidoClienteService.savePedido(salvo.getSlug(), pedido(itemSalvo, "74999990001"), null);

        // Salvar o restaurante de novo (aparência, por exemplo) não pode regravar o contador antigo.
        final Restaurante recarregado = restauranteRepository.findById(salvo.getId()).orElseThrow();
        recarregado.setCorDestaque("#ff0000");
        restauranteRepository.save(recarregado);

        final PedidoCriadoResponseDTO segundo = pedidoClienteService.savePedido(salvo.getSlug(), pedido(itemSalvo, "74999990002"), null);

        assertThat(primeiro.numero()).isEqualTo(1);
        assertThat(segundo.numero()).isEqualTo(2);
        assertThat(primeiro.total()).isEqualByComparingTo("14.00");
    }
}
