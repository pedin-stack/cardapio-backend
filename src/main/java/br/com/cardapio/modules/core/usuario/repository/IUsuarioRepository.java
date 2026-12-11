package br.com.cardapio.modules.core.usuario.repository;

import br.com.cardapio.modules.core.usuario.enums.StatusUsuario;
import br.com.cardapio.modules.core.usuario.model.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório da entidade {@link Usuario}.
 */
@Repository
public interface IUsuarioRepository extends JpaRepository<Usuario, UUID> {

    /** Carrega perfil, permissões e restaurante juntos: é a consulta do filtro JWT (evita N+1). */
    @EntityGraph(attributePaths = {"perfil", "perfil.permissoes", "restaurante"})
    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPerfilNome(String nomePerfil);

    /** O gestor do restaurante: o primeiro usuário com o perfil de gestor (a equipe do restaurante tem outros perfis). */
    Optional<Usuario> findFirstByRestauranteIdAndPerfilNome(UUID restauranteId, String perfilNome);

    @EntityGraph(attributePaths = "perfil")
    List<Usuario> findByRestauranteIdAndPerfilNomeInOrderByNomeAsc(UUID restauranteId, Collection<String> perfilNomes);

    Optional<Usuario> findByIdAndRestauranteIdAndPerfilNomeIn(UUID id, UUID restauranteId, Collection<String> perfilNomes);

    List<Usuario> findByRestauranteIdAndPerfilNomeAndStatusOrderByNomeAsc(UUID restauranteId, String perfilNome, StatusUsuario status);
}
