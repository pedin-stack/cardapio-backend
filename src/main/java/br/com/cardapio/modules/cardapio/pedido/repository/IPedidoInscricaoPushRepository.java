package br.com.cardapio.modules.cardapio.pedido.repository;

import br.com.cardapio.modules.cardapio.pedido.model.PedidoInscricaoPush;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório da entidade {@link PedidoInscricaoPush}.
 */
@Repository
public interface IPedidoInscricaoPushRepository extends JpaRepository<PedidoInscricaoPush, UUID> {

    List<PedidoInscricaoPush> findByPedidoId(UUID pedidoId);

    Optional<PedidoInscricaoPush> findByPedidoIdAndEndpoint(UUID pedidoId, String endpoint);

    long countByPedidoId(UUID pedidoId);

    /** Grava a inscrição ou, se o navegador já está inscrito no pedido, só atualiza as chaves. */
    @Modifying
    @Query(nativeQuery = true, value = "INSERT INTO pedido_inscricoes_push (id, pedido_id, endpoint, p256dh, auth, criado_em) "
            + "VALUES (:id, :pedidoId, :endpoint, :p256dh, :auth, :criadoEm) "
            + "ON CONFLICT (pedido_id, endpoint) DO UPDATE SET p256dh = EXCLUDED.p256dh, auth = EXCLUDED.auth")
    int upsertInscricao(@Param("id") UUID id, @Param("pedidoId") UUID pedidoId, @Param("endpoint") String endpoint,
                        @Param("p256dh") String p256dh, @Param("auth") String auth, @Param("criadoEm") LocalDateTime criadoEm);
}
