package br.com.cardapio.modules.cardapio.pedido.service;

import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.infrastructure.exception.BusinessExceptionMessage;
import br.com.cardapio.infrastructure.push.WebPushClient;
import br.com.cardapio.infrastructure.service.TokenService;
import br.com.cardapio.modules.cardapio.adicional.model.Adicional;
import br.com.cardapio.modules.cardapio.adicional.repository.IAdicionalRepository;
import br.com.cardapio.modules.cardapio.cliente.model.Cliente;
import br.com.cardapio.modules.cardapio.cliente.repository.IClienteRepository;
import br.com.cardapio.modules.cardapio.itemcardapio.model.Especificacao;
import br.com.cardapio.modules.cardapio.itemcardapio.model.ItemCardapio;
import br.com.cardapio.modules.cardapio.itemcardapio.repository.IItemCardapioRepository;
import br.com.cardapio.modules.cardapio.pedido.dto.request.ConsultaPedidosRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.InscricaoPushRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoItemRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.request.PedidoRequestDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.ChavePushResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoClienteResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoCriadoResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.dto.response.PedidoMensagemResponseDTO;
import br.com.cardapio.modules.cardapio.pedido.enums.FormaPagamento;
import br.com.cardapio.modules.cardapio.pedido.enums.StatusPedido;
import br.com.cardapio.modules.cardapio.pedido.model.Pedido;
import br.com.cardapio.modules.cardapio.pedido.model.PedidoItem;
import br.com.cardapio.modules.cardapio.pedido.model.PedidoMensagem;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoInscricaoPushRepository;
import br.com.cardapio.modules.cardapio.pedido.repository.IPedidoRepository;
import br.com.cardapio.modules.cardapio.pedido.validation.PadraoPedido;
import br.com.cardapio.modules.core.restaurante.model.Restaurante;
import br.com.cardapio.modules.core.restaurante.repository.IRestauranteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pedidos de delivery feitos no cardápio público: criação (preço sempre calculado no servidor), consulta pelos tokens
 * guardados no navegador e inscrição no push.
 */
@Service
@RequiredArgsConstructor
public class PedidoClienteService implements IPedidoClienteService {

    private static final int TAMANHO_CHAVE_P256DH = 65;
    private static final int TAMANHO_SEGREDO_AUTH = 16;
    private static final String SEPARADOR_DETALHES = " · ";

    private final IPedidoRepository pedidoRepository;
    private final IPedidoInscricaoPushRepository inscricaoPushRepository;
    private final IRestauranteRepository restauranteRepository;
    private final IItemCardapioRepository itemCardapioRepository;
    private final IAdicionalRepository adicionalRepository;
    private final IClienteRepository clienteRepository;
    private final TokenService tokenService;
    private final WebPushClient webPushClient;

    @Override
    @Transactional
    public PedidoCriadoResponseDTO savePedido(final String slug, final PedidoRequestDTO dto, final String tokenCliente) {
        final Restaurante restaurante = findRestauranteAtivoOrThrow(slug);
        if (!restaurante.isDeliveryAtivo()) {
            throw new BusinessException(BusinessExceptionMessage.DELIVERY_INDISPONIVEL.getMessage());
        }
        final UUID restauranteId = restaurante.getId();
        final List<PedidoItemRequestDTO> itensDto = dto.itens();
        // Redundante com o DTO de propósito (ADR 0010): a regra não pode depender só da validação do controller.
        if (itensDto == null || itensDto.isEmpty() || itensDto.size() > PadraoPedido.MAXIMO_ITENS) {
            throw new BusinessException(BusinessExceptionMessage.PEDIDO_ITENS_INVALIDOS.getMessage());
        }
        final String telefone = dto.telefone();

        final Pedido pedido = new Pedido();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (final PedidoItem linha : buildLinhas(restauranteId, itensDto, pedido)) {
            subtotal = subtotal.add(linha.getValorUnitario().multiply(BigDecimal.valueOf(linha.getQuantidade())));
            pedido.getItens().add(linha);
        }
        final BigDecimal taxaEntrega = restaurante.getTaxaEntrega() == null ? BigDecimal.ZERO : restaurante.getTaxaEntrega();
        final BigDecimal total = subtotal.add(taxaEntrega);
        // Troco só existe no dinheiro; nos outros meios o valor enviado é descartado.
        final BigDecimal trocoPara = dto.formaPagamento() == FormaPagamento.DINHEIRO ? dto.trocoPara() : null;
        if (trocoPara != null && trocoPara.compareTo(total) < 0) {
            throw new BusinessException(BusinessExceptionMessage.TROCO_INSUFICIENTE.getMessage());
        }

        // Token inválido não bloqueia o pedido: nome e telefone vêm sempre do corpo (ADR 0005, o telefone pode ser de outra pessoa).
        final Cliente cliente = Optional.ofNullable(tokenService.validateTokenCliente(tokenCliente))
                .flatMap(clienteId -> clienteRepository.findByIdAndRestauranteId(clienteId, restauranteId))
                .orElse(null);
        final Long numero = pedidoRepository.incrementUltimoNumeroPedido(restauranteId);
        if (numero == null) {
            throw new BusinessException(BusinessExceptionMessage.DELIVERY_INDISPONIVEL.getMessage());
        }
        // A contagem vem depois do incremento de propósito: o UPDATE trava a linha do restaurante e serializa os pedidos
        // simultâneos, então a contagem já enxerga os gravados por quem passou antes. Se estourar, o rollback desfaz o número.
        // DECISÃO: no máximo 2 pedidos RECEBIDO por telefone — o X-Device-ID e o segredo do front não barram robô, e o
        // pedido falso ocupa o painel do restaurante; é uma barreira barata por telefone (alternativa descartada: captcha).
        if (pedidoRepository.countByRestauranteIdAndTelefoneAndStatus(restauranteId, telefone, StatusPedido.RECEBIDO)
                >= PadraoPedido.MAXIMO_PEDIDOS_EM_ABERTO) {
            throw new BusinessException(BusinessExceptionMessage.PEDIDOS_EM_ABERTO.getMessage());
        }

        pedido.setRestaurante(restaurante);
        pedido.setCliente(cliente);
        pedido.setNumero(numero);
        pedido.setStatus(StatusPedido.RECEBIDO);
        pedido.setNome(dto.nome().trim());
        pedido.setTelefone(telefone);
        pedido.setEmail(vazioParaNulo(dto.email()) == null ? null : dto.email().trim().toLowerCase(Locale.ROOT));
        pedido.setEndereco(dto.endereco().trim());
        pedido.setBairro(dto.bairro().trim());
        pedido.setComplemento(vazioParaNulo(dto.complemento()));
        pedido.setLatitude(dto.latitude().setScale(6, RoundingMode.HALF_UP));
        pedido.setLongitude(dto.longitude().setScale(6, RoundingMode.HALF_UP));
        pedido.setFormaPagamento(dto.formaPagamento());
        pedido.setTrocoPara(trocoPara);
        pedido.setObservacao(vazioParaNulo(dto.observacao()));
        pedido.setSubtotal(subtotal);
        pedido.setTaxaEntrega(taxaEntrega);
        pedido.setTotal(total);
        final PedidoMensagem recebido = new PedidoMensagem();
        recebido.setPedido(pedido);
        recebido.setStatus(StatusPedido.RECEBIDO);
        pedido.getMensagens().add(recebido);

        final Pedido salvo = pedidoRepository.save(pedido);
        return new PedidoCriadoResponseDTO(salvo.getId(), salvo.getNumero(), tokenService.generateTokenPedido(salvo.getId()), salvo.getTotal());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PedidoClienteResponseDTO> findPedidos(final String slug, final ConsultaPedidosRequestDTO dto) {
        final Restaurante restaurante = findRestauranteAtivoOrThrow(slug);
        return findPedidosDosTokens(restaurante.getId(), dto.tokens()).stream()
                .map(pedido -> mapToPedidoClienteResponseDTO(pedido, restaurante.getNome()))
                .toList();
    }

    @Override
    @Transactional
    public void saveInscricaoPush(final String slug, final InscricaoPushRequestDTO dto) {
        final Restaurante restaurante = findRestauranteAtivoOrThrow(slug);
        if (!WebPushClient.isEndpointPermitido(dto.endpoint())
                || !hasTamanho(dto.p256dh(), TAMANHO_CHAVE_P256DH, (byte) 0x04)
                || !hasTamanho(dto.auth(), TAMANHO_SEGREDO_AUTH, null)) {
            throw new BusinessException(BusinessExceptionMessage.INSCRICAO_PUSH_INVALIDA.getMessage());
        }
        // DECISÃO: limite de inscrições por pedido aproximado sob concorrência (duas inscrições simultâneas com endpoints
        // diferentes podem passar de 5) — exige o token do pedido, então o abuso é caro e o efeito pequeno (alternativa
        // descartada: travar o pedido com PESSIMISTIC_WRITE a cada inscrição).
        for (final Pedido pedido : findPedidosDosTokens(restaurante.getId(), dto.tokens())) {
            final boolean jaInscrito = inscricaoPushRepository.findByPedidoIdAndEndpoint(pedido.getId(), dto.endpoint()).isPresent();
            if (!jaInscrito && inscricaoPushRepository.countByPedidoId(pedido.getId()) >= PadraoPedido.MAXIMO_INSCRICOES_POR_PEDIDO) {
                continue;
            }
            // Upsert nativo: duas inscrições simultâneas do mesmo navegador estouravam o índice único, e o handler global
            // logava a exceção com o endpoint inteiro (credencial do navegador). ON CONFLICT atualiza as chaves sem erro.
            inscricaoPushRepository.upsertInscricao(UUID.randomUUID(), pedido.getId(), dto.endpoint(), dto.p256dh(), dto.auth(),
                    LocalDateTime.now());
        }
    }

    @Override
    public Optional<ChavePushResponseDTO> findChavePush() {
        return webPushClient.isAtivo() ? Optional.of(new ChavePushResponseDTO(webPushClient.getChavePublica())) : Optional.empty();
    }

    // ---- Helpers Privados ----

    private Restaurante findRestauranteAtivoOrThrow(final String slug) {
        return restauranteRepository.findBySlugAndAtivoTrue(slug)
                .orElseThrow(() -> new BusinessException(BusinessExceptionMessage.SERVICO_INDISPONIVEL.getMessage()));
    }

    /** Pedidos do restaurante cujos tokens são válidos, do mais novo ao mais antigo; o resto é ignorado. */
    private List<Pedido> findPedidosDosTokens(final UUID restauranteId, final List<String> tokens) {
        final Set<UUID> ids = (tokens == null ? List.<String>of() : tokens).stream()
                .map(tokenService::validateTokenPedido)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return ids.isEmpty() ? List.of() : pedidoRepository.findByIdInAndRestauranteIdOrderByCriadoEmDesc(ids, restauranteId);
    }

    /** Valida cada item contra o cardápio e monta as linhas com o preço do servidor. */
    private List<PedidoItem> buildLinhas(final UUID restauranteId, final List<PedidoItemRequestDTO> itensDto, final Pedido pedido) {
        final Set<UUID> itemIds = itensDto.stream().map(PedidoItemRequestDTO::itemId).collect(Collectors.toSet());
        final Map<UUID, ItemCardapio> itens = itemCardapioRepository.findByIdInAndRestauranteId(itemIds, restauranteId).stream()
                .collect(Collectors.toMap(ItemCardapio::getId, Function.identity()));
        final boolean pedeAdicional = itensDto.stream().anyMatch(item -> item.adicionalIds() != null && !item.adicionalIds().isEmpty());
        final Map<UUID, Adicional> adicionais = pedeAdicional
                ? adicionalRepository.findByRestauranteId(restauranteId).stream().collect(Collectors.toMap(Adicional::getId, Function.identity()))
                : Map.of();

        final List<PedidoItem> linhas = new ArrayList<>();
        for (int posicao = 0; posicao < itensDto.size(); posicao++) {
            final PedidoItemRequestDTO itemDto = itensDto.get(posicao);
            final ItemCardapio item = itens.get(itemDto.itemId());
            if (item == null || !item.isAtivo()) {
                throw new BusinessException(BusinessExceptionMessage.NOT_FOUND.getMessage());
            }
            final Integer quantidade = itemDto.quantidade();
            if (quantidade == null || quantidade < 1 || quantidade > PadraoPedido.QUANTIDADE_MAXIMA) {
                throw new BusinessException(BusinessExceptionMessage.PEDIDO_QUANTIDADE_INVALIDA.getMessage());
            }

            final List<String> detalhes = new ArrayList<>();
            for (final Especificacao especificacao : item.getEspecificacoes()) {
                final String escolha = itemDto.escolhas() == null ? null : itemDto.escolhas().get(especificacao.nome());
                if (escolha == null || !especificacao.opcoes().contains(escolha)) {
                    throw new BusinessException(BusinessExceptionMessage.ESCOLHA_OBRIGATORIA.getMessage());
                }
                detalhes.add(escolha);
            }
            BigDecimal valorUnitario = item.getValor() == null ? BigDecimal.ZERO : item.getValor();
            final List<UUID> adicionalIds = itemDto.adicionalIds() == null ? List.of() : itemDto.adicionalIds().stream().distinct().toList();
            for (final UUID adicionalId : adicionalIds) {
                final Adicional adicional = adicionais.get(adicionalId);
                if (adicional == null || adicional.getItens().stream().noneMatch(ligado -> ligado.getId().equals(item.getId()))) {
                    throw new BusinessException(BusinessExceptionMessage.ADICIONAL_INDISPONIVEL.getMessage());
                }
                valorUnitario = valorUnitario.add(adicional.getValor());
                detalhes.add("+ " + adicional.getNome());
            }

            final PedidoItem linha = new PedidoItem();
            linha.setPedido(pedido);
            linha.setItem(item);
            linha.setPosicao((short) posicao);
            linha.setNome(item.getNome());
            linha.setDetalhes(detalhes.isEmpty() ? null : cortar(String.join(SEPARADOR_DETALHES, detalhes)));
            linha.setQuantidade(quantidade.shortValue());
            linha.setValorUnitario(valorUnitario);
            linhas.add(linha);
        }
        return linhas;
    }

    private static String cortar(final String detalhes) {
        return detalhes.length() > PadraoPedido.TAMANHO_MAXIMO_DETALHES ? detalhes.substring(0, PadraoPedido.TAMANHO_MAXIMO_DETALHES) : detalhes;
    }

    /** O texto é base64url (com ou sem padding) de exatamente {@code tamanho} bytes e, se pedido, começa por {@code primeiroByte}. */
    private static boolean hasTamanho(final String valor, final int tamanho, final Byte primeiroByte) {
        final byte[] bytes = WebPushClient.decodeBase64Url(valor);
        return bytes != null && bytes.length == tamanho && (primeiroByte == null || bytes[0] == primeiroByte);
    }

    private static String vazioParaNulo(final String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static PedidoClienteResponseDTO mapToPedidoClienteResponseDTO(final Pedido pedido, final String restauranteNome) {
        return new PedidoClienteResponseDTO(
                pedido.getId(),
                pedido.getNumero(),
                pedido.getStatus(),
                pedido.getCriadoEm(),
                restauranteNome,
                pedido.getItens().stream().map(PedidoService::mapToPedidoItemResponseDTO).toList(),
                pedido.getSubtotal(),
                pedido.getTaxaEntrega(),
                pedido.getTotal(),
                pedido.getFormaPagamento(),
                pedido.getTrocoPara(),
                pedido.getEndereco(),
                pedido.getBairro(),
                pedido.getComplemento(),
                pedido.getMensagens().stream()
                        .map(mensagem -> new PedidoMensagemResponseDTO(
                                mensagem.getStatus(), mensagem.getStatus().textoPara(pedido.getNumero()), mensagem.getCriadoEm()))
                        .toList());
    }
}
