-- =====================================================================
-- Delivery — configuração do restaurante, pedidos, itens, mensagens de status e inscrições de push.
-- O pedido guarda cópia do que o cliente viu (nome do item, preço, endereço): editar o cardápio depois não muda o pedido.
-- =====================================================================

-- DECISÃO: ultimo_numero_pedido não é mapeado na entidade Restaurante — sem @DynamicUpdate o Hibernate regrava todas as
-- colunas mapeadas ao salvar a aparência e devolveria o valor antigo, duplicando número de pedido; só o UPDATE ... RETURNING
-- atômico do IPedidoRepository mexe nesta coluna (alternativa descartada: mapear a coluna com @DynamicUpdate).
ALTER TABLE public.restaurantes ADD COLUMN delivery_ativo BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE public.restaurantes ADD COLUMN taxa_entrega NUMERIC(10,2) NOT NULL DEFAULT 0;
ALTER TABLE public.restaurantes ADD COLUMN ultimo_numero_pedido BIGINT NOT NULL DEFAULT 0;

CREATE TABLE public.pedidos (
    id               UUID          NOT NULL DEFAULT gen_random_uuid(),
    restaurante_id   UUID          NOT NULL,
    cliente_id       UUID,
    entregador_id    UUID,
    numero           BIGINT        NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    nome             VARCHAR(120)  NOT NULL,
    telefone         VARCHAR(11)   NOT NULL,
    email            VARCHAR(160),
    endereco         VARCHAR(200)  NOT NULL,
    bairro           VARCHAR(80)   NOT NULL,
    complemento      VARCHAR(120),
    latitude         NUMERIC(9,6)  NOT NULL,
    longitude        NUMERIC(9,6)  NOT NULL,
    forma_pagamento  VARCHAR(10)   NOT NULL,
    troco_para       NUMERIC(10,2),
    observacao       VARCHAR(300),
    subtotal         NUMERIC(10,2) NOT NULL,
    taxa_entrega     NUMERIC(10,2) NOT NULL,
    total            NUMERIC(10,2) NOT NULL,
    criado_em        TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em    TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pedidos_pkey PRIMARY KEY (id),
    CONSTRAINT fk_pedidos_restaurantes FOREIGN KEY (restaurante_id) REFERENCES public.restaurantes (id) ON DELETE CASCADE,
    CONSTRAINT fk_pedidos_clientes FOREIGN KEY (cliente_id) REFERENCES public.clientes (id) ON DELETE SET NULL,
    CONSTRAINT fk_pedidos_usuarios_entregador FOREIGN KEY (entregador_id) REFERENCES public.usuarios (id) ON DELETE SET NULL
);

CREATE UNIQUE INDEX uk_pedidos_restaurante_numero ON public.pedidos (restaurante_id, numero);
CREATE INDEX idx_pedidos_restaurante_status_criado_em ON public.pedidos (restaurante_id, status, criado_em);
CREATE INDEX idx_pedidos_entregador_status ON public.pedidos (entregador_id, status);
CREATE INDEX idx_pedidos_restaurante_telefone_status ON public.pedidos (restaurante_id, telefone, status);
-- FK com SET NULL: sem índice, cada exclusão de cliente varre pedidos inteira.
CREATE INDEX idx_pedidos_cliente_id ON public.pedidos (cliente_id);

CREATE TABLE public.pedido_itens (
    id              UUID          NOT NULL DEFAULT gen_random_uuid(),
    pedido_id       UUID          NOT NULL,
    item_id         UUID,
    posicao         SMALLINT      NOT NULL,
    nome            VARCHAR(120)  NOT NULL,
    detalhes        VARCHAR(500),
    quantidade      SMALLINT      NOT NULL,
    valor_unitario  NUMERIC(10,2) NOT NULL,
    CONSTRAINT pedido_itens_pkey PRIMARY KEY (id),
    CONSTRAINT fk_pedido_itens_pedidos FOREIGN KEY (pedido_id) REFERENCES public.pedidos (id) ON DELETE CASCADE,
    CONSTRAINT fk_pedido_itens_itens_cardapio FOREIGN KEY (item_id) REFERENCES public.itens_cardapio (id) ON DELETE SET NULL
);

CREATE INDEX idx_pedido_itens_pedido_id ON public.pedido_itens (pedido_id);
-- FK com SET NULL: sem índice, cada exclusão de item varre pedido_itens inteira.
CREATE INDEX idx_pedido_itens_item_id ON public.pedido_itens (item_id);

CREATE TABLE public.pedido_mensagens (
    id         UUID         NOT NULL DEFAULT gen_random_uuid(),
    pedido_id  UUID         NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    criado_em  TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT pedido_mensagens_pkey PRIMARY KEY (id),
    CONSTRAINT fk_pedido_mensagens_pedidos FOREIGN KEY (pedido_id) REFERENCES public.pedidos (id) ON DELETE CASCADE
);

CREATE INDEX idx_pedido_mensagens_pedido_criado_em ON public.pedido_mensagens (pedido_id, criado_em);

CREATE TABLE public.pedido_inscricoes_push (
    id         UUID         NOT NULL DEFAULT gen_random_uuid(),
    pedido_id  UUID         NOT NULL,
    endpoint   VARCHAR(500) NOT NULL,
    p256dh     VARCHAR(100) NOT NULL,
    auth       VARCHAR(40)  NOT NULL,
    criado_em  TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT pedido_inscricoes_push_pkey PRIMARY KEY (id),
    CONSTRAINT fk_pedido_inscricoes_push_pedidos FOREIGN KEY (pedido_id) REFERENCES public.pedidos (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_pedido_inscricoes_push_pedido_endpoint ON public.pedido_inscricoes_push (pedido_id, endpoint);
