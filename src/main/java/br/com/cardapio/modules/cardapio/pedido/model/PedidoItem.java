package br.com.cardapio.modules.cardapio.pedido.model;

import br.com.cardapio.infrastructure.model.PersistenceEntity;
import br.com.cardapio.modules.cardapio.itemcardapio.model.ItemCardapio;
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

import java.math.BigDecimal;

/**
 * Linha do pedido: cópia do nome e do preço que o cliente viu (o item do cardápio pode mudar ou sumir depois).
 */
@Entity
@Table(name = "pedido_itens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class PedidoItem extends PersistenceEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Pedido pedido;

    /** Nulo se o item do cardápio foi excluído depois do pedido. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ItemCardapio item;

    /** Ordem da linha no pedido, a do carrinho do cliente. */
    @Column(name = "posicao", nullable = false)
    private short posicao;

    @Column(name = "nome", nullable = false, length = 120)
    private String nome;

    /** Opções escolhidas e adicionais, já em texto. */
    @Column(name = "detalhes", length = 500)
    private String detalhes;

    @Column(name = "quantidade", nullable = false)
    private short quantidade;

    /** Preço do item mais os adicionais, calculado no servidor. */
    @Column(name = "valor_unitario", nullable = false, precision = 10, scale = 2)
    private BigDecimal valorUnitario;
}
