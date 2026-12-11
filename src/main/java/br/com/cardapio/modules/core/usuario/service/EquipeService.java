package br.com.cardapio.modules.core.usuario.service;

import br.com.cardapio.config.cache.RedisCacheConfig;
import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.infrastructure.exception.BusinessExceptionMessage;
import br.com.cardapio.modules.core.perfil.model.Perfil;
import br.com.cardapio.modules.core.perfil.repository.IPerfilRepository;
import br.com.cardapio.modules.core.restaurante.repository.IRestauranteRepository;
import br.com.cardapio.modules.core.shared.util.RestauranteLogadoUtil;
import br.com.cardapio.modules.core.usuario.dto.request.MembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.request.StatusMembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.response.MembroEquipeResponseDTO;
import br.com.cardapio.modules.core.usuario.enums.PapelEquipe;
import br.com.cardapio.modules.core.usuario.model.Usuario;
import br.com.cardapio.modules.core.usuario.repository.IUsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Equipe do restaurante: o gestor cadastra, desativa e apaga funcionários e entregadores. Toda consulta e mutação
 * filtra pelo restaurante da sessão e só enxerga os perfis de equipe, então o gestor nunca é alcançado por aqui.
 * As mutações limpam o cache {@code userDetails}: o status e o perfil decidem a autenticação (ADR 0015).
 */
@Service
@RequiredArgsConstructor
public class EquipeService implements IEquipeService {

    private static final List<String> PERFIS_EQUIPE = Arrays.stream(PapelEquipe.values()).map(PapelEquipe::getPerfilNome).toList();

    private final IUsuarioRepository usuarioRepository;
    private final IPerfilRepository perfilRepository;
    private final IRestauranteRepository restauranteRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(readOnly = true)
    public List<MembroEquipeResponseDTO> findEquipe(final UsuarioUserDetailsDTO usuarioLogado) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        return usuarioRepository.findByRestauranteIdAndPerfilNomeInOrderByNomeAsc(restauranteId, PERFIS_EQUIPE).stream()
                .map(EquipeService::mapToMembroEquipeResponseDTO)
                .toList();
    }

    @Override
    @Transactional
    @CacheEvict(value = RedisCacheConfig.CACHE_USER_DETAILS, allEntries = true)
    public MembroEquipeResponseDTO saveMembro(final UsuarioUserDetailsDTO usuarioLogado, final MembroEquipeRequestDTO dto) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        final String email = dto.email().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException(BusinessExceptionMessage.EMAIL_ALREADY_EXISTS.getMessage());
        }
        final Perfil perfil = perfilRepository.findByNome(dto.papel().getPerfilNome())
                .orElseThrow(() -> new BusinessException(BusinessExceptionMessage.NOT_FOUND.getMessage()));

        final Usuario membro = new Usuario();
        membro.setNome(dto.nome().trim());
        membro.setEmail(email);
        membro.setSenha(passwordEncoder.encode(dto.senha()));
        membro.setPerfil(perfil);
        membro.setRestaurante(restauranteRepository.getReferenceById(restauranteId));
        return mapToMembroEquipeResponseDTO(usuarioRepository.save(membro));
    }

    @Override
    @Transactional
    @CacheEvict(value = RedisCacheConfig.CACHE_USER_DETAILS, allEntries = true)
    public MembroEquipeResponseDTO updateStatusMembro(final UsuarioUserDetailsDTO usuarioLogado, final UUID id,
                                                      final StatusMembroEquipeRequestDTO dto) {
        final Usuario membro = findMembroOrThrow(usuarioLogado, id);
        membro.setStatus(dto.status());
        return mapToMembroEquipeResponseDTO(membro);
    }

    @Override
    @Transactional
    @CacheEvict(value = RedisCacheConfig.CACHE_USER_DETAILS, allEntries = true)
    public void deleteMembro(final UsuarioUserDetailsDTO usuarioLogado, final UUID id) {
        usuarioRepository.delete(findMembroOrThrow(usuarioLogado, id));
    }

    // ---- Helpers Privados ----

    private Usuario findMembroOrThrow(final UsuarioUserDetailsDTO usuarioLogado, final UUID id) {
        final UUID restauranteId = RestauranteLogadoUtil.findRestauranteIdOrThrow(usuarioLogado);
        return usuarioRepository.findByIdAndRestauranteIdAndPerfilNomeIn(id, restauranteId, PERFIS_EQUIPE)
                .orElseThrow(() -> new BusinessException(BusinessExceptionMessage.NOT_FOUND.getMessage()));
    }

    private static MembroEquipeResponseDTO mapToMembroEquipeResponseDTO(final Usuario membro) {
        return new MembroEquipeResponseDTO(
                membro.getId(),
                membro.getNome(),
                membro.getEmail(),
                PapelEquipe.of(membro.getPerfil().getNome()),
                membro.getStatus());
    }
}
