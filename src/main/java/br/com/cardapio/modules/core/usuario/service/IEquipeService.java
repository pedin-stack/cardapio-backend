package br.com.cardapio.modules.core.usuario.service;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.modules.core.usuario.dto.request.MembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.request.StatusMembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.response.MembroEquipeResponseDTO;

import java.util.List;
import java.util.UUID;

/**
 * Contrato da equipe (funcionários e entregadores) do restaurante do gestor logado.
 */
public interface IEquipeService {

    /** Equipe do restaurante da sessão, por nome. */
    List<MembroEquipeResponseDTO> findEquipe(UsuarioUserDetailsDTO usuarioLogado);

    /**
     * Cadastra um membro com o perfil do papel informado.
     *
     * @throws BusinessException {@code EMAIL_ALREADY_EXISTS} (409)
     */
    MembroEquipeResponseDTO saveMembro(UsuarioUserDetailsDTO usuarioLogado, MembroEquipeRequestDTO dto);

    /**
     * Ativa ou desativa o membro.
     *
     * @throws BusinessException {@code NOT_FOUND} se não for da equipe do restaurante (o gestor nunca é)
     */
    MembroEquipeResponseDTO updateStatusMembro(UsuarioUserDetailsDTO usuarioLogado, UUID id, StatusMembroEquipeRequestDTO dto);

    /**
     * Exclui o membro.
     *
     * @throws BusinessException {@code NOT_FOUND} se não for da equipe do restaurante (o gestor nunca é)
     */
    void deleteMembro(UsuarioUserDetailsDTO usuarioLogado, UUID id);
}
