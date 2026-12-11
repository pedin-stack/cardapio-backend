package br.com.cardapio.modules.cardapio.pedido.repository;

import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import br.com.cardapio.modules.cardapio.pedido.model.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório da entidade {@link Pedido}. Toda consulta recebe o restaurante ou o entregador (isolamento);
 * itens e mensagens carregam em lote ({@code @BatchSize}) e o entregador vem junto ({@code @EntityGraph}).
 */
@Repository
public interface IPedidoRepository extends JpaRepository<Pedido, UUID> {

    /**
     * Reserva o próximo número de pedido do restaurante, de forma atômica (devolve nulo se o restaurante não está
     * ativo com delivery ligado). O UPDATE trava a linha até o commit, o que serializa os pedidos do restaurante.
     * <p>
     * Sem {@code @Modifying} de propósito: com ele o pgjdbc recebe um ResultSet no {@code executeUpdate} e falha;
     * sem ele o Hibernate 7.1 executa a consulta nativa como leitura e devolve o {@code RETURNING}.
     * </p>
     */
    @Query(value = "UPDATE restaurantes SET ultimo_numero_pedido = ultimo_numero_pedido + 1 "
            + "WHERE id = :restauranteId AND ativo AND delivery_ativo RETURNING ultimo_numero_pedido", nativeQuery = true)
    Long incrementUltimoNumeroPedido(@Param("restauranteId") UUID restauranteId);

    long countByRestauranteIdAndTelefoneAndStatus(UUID restauranteId, String telefone, StatusPedido status);

    @EntityGraph(attributePaths = "entregador")
    List<Pedido> findByRestauranteIdAndStatusInOrderByCriadoEmAsc(UUID restauranteId, Collection<StatusPedido> status);

    @EntityGraph(attributePaths = "entregador")
    Page<Pedido> findByRestauranteIdAndStatusInOrderByCriadoEmDesc(UUID restauranteId, Collection<StatusPedido> status, Pageable pageable);

    /**
     * Só para mutação de status ou entregador. Com {@code FOR UPDATE} em READ COMMITTED, o segundo toque simultâneo
     * espera o primeiro, relê o status já gravado e cai no "sem efeito"; sem a trava seriam duas mensagens e dois pushes.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Pedido> findByIdAndRestauranteId(UUID id, UUID restauranteId);

    @EntityGraph(attributePaths = "entregador")
    List<Pedido> findByEntregadorIdAndStatusInOrderByCriadoEmAsc(UUID entregadorId, Collection<StatusPedido> status);

    /**
     * Só para mutação do status da entrega. Com {@code FOR UPDATE} em READ COMMITTED, o segundo toque simultâneo
     * espera o primeiro, relê o status já gravado e cai no "sem efeito"; sem a trava seriam duas mensagens e dois pushes.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Pedido> findByIdAndEntregadorId(UUID id, UUID entregadorId);

    List<Pedido> findByIdInAndRestauranteIdOrderByCriadoEmDesc(Collection<UUID> ids, UUID restauranteId);
}
