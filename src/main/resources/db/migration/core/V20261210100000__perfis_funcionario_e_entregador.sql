-- =====================================================================
-- Core — perfis da equipe do restaurante e permissões do delivery.
-- Funcionário Restaurante: acompanha e atualiza os pedidos. Entregador: só as entregas atribuídas a ele.
-- O gestor também acompanha e atualiza os pedidos. Quem cadastra a equipe é o gestor (ADR-0001).
-- =====================================================================

INSERT INTO public.permissao (nome) VALUES
('CARDAPIO_PEDIDO_VISUALIZAR_PROPRIOS'),
('CARDAPIO_PEDIDO_ATUALIZAR'),
('CARDAPIO_ENTREGA_VISUALIZAR_PROPRIAS'),
('CARDAPIO_ENTREGA_ATUALIZAR')
ON CONFLICT DO NOTHING;

INSERT INTO public.perfis (id, nome, descricao, modulo, imutavel) VALUES
('5b0c1d2e-0000-4000-8000-000000000003', 'Funcionário Restaurante', 'Acompanha e atualiza os pedidos do próprio restaurante.', 'CARDAPIO', true),
('5b0c1d2e-0000-4000-8000-000000000004', 'Entregador', 'Vê e atualiza as entregas atribuídas a ele.', 'CARDAPIO', true)
ON CONFLICT DO NOTHING;

INSERT INTO public.perfil_permissoes (perfil_id, permissao) VALUES
('5b0c1d2e-0000-4000-8000-000000000002', 'CARDAPIO_PEDIDO_VISUALIZAR_PROPRIOS'),
('5b0c1d2e-0000-4000-8000-000000000002', 'CARDAPIO_PEDIDO_ATUALIZAR'),
('5b0c1d2e-0000-4000-8000-000000000003', 'CARDAPIO_PEDIDO_VISUALIZAR_PROPRIOS'),
('5b0c1d2e-0000-4000-8000-000000000003', 'CARDAPIO_PEDIDO_ATUALIZAR'),
('5b0c1d2e-0000-4000-8000-000000000004', 'CARDAPIO_ENTREGA_VISUALIZAR_PROPRIAS'),
('5b0c1d2e-0000-4000-8000-000000000004', 'CARDAPIO_ENTREGA_ATUALIZAR')
ON CONFLICT DO NOTHING;
