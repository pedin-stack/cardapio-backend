package br.com.cardapio.modules.cardapio.pedido.model;

import br.com.cardapio.infrastructure.model.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Inscrição de push de um navegador para acompanhar um pedido. Os dados são credenciais do navegador:
 * nunca saem em resposta nem em log.
 */
@Entity
@Table(name = "pedido_inscricoes_push")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class PedidoInscricaoPush extends PersistenceEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Pedido pedido;

    @Column(name = "endpoint", nullable = false, length = 500)
    @ToString.Exclude
    private String endpoint;

    @Column(name = "p256dh", nullable = false, length = 100)
    @ToString.Exclude
    private String p256dh;

    @Column(name = "auth", nullable = false, length = 40)
    @ToString.Exclude
    private String auth;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;
}
