package br.com.cardapio.modules.core.usuario.service;

import br.com.cardapio.config.security.dto.UsuarioUserDetailsDTO;
import br.com.cardapio.infrastructure.exception.BusinessException;
import br.com.cardapio.infrastructure.exception.BusinessExceptionMessage;
import br.com.cardapio.modules.core.perfil.model.Perfil;
import br.com.cardapio.modules.core.perfil.repository.IPerfilRepository;
import br.com.cardapio.modules.core.restaurante.repository.IRestauranteRepository;
import br.com.cardapio.modules.core.usuario.dto.request.MembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.request.StatusMembroEquipeRequestDTO;
import br.com.cardapio.modules.core.usuario.dto.response.MembroEquipeResponseDTO;
import br.com.cardapio.modules.core.usuario.enums.PapelEquipe;
import br.com.cardapio.modules.core.usuario.enums.StatusUsuario;
import br.com.cardapio.modules.core.usuario.model.Usuario;
import br.com.cardapio.modules.core.usuario.repository.IUsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquipeServiceTest {

    private final UUID restauranteId = UUID.randomUUID();
    private final UUID membroId = UUID.randomUUID();
    private final UsuarioUserDetailsDTO gestor = new UsuarioUserDetailsDTO(UUID.randomUUID(), "Gestor", "g@cafe.com", "h",
            StatusUsuario.ATIVO, Perfil.GESTOR_RESTAURANTE, restauranteId, true, Set.of());

    @Mock
    private IUsuarioRepository usuarioRepository;
    @Mock
    private IPerfilRepository perfilRepository;
    @Mock
    private IRestauranteRepository restauranteRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private EquipeService equipeService;

    @Test
    @DisplayName("E-mail já usado (em qualquer caixa) responde 409 e não cria a conta")
    void saveMembro_EmailRepetido_LancaEmailAlreadyExists() {
        when(usuarioRepository.existsByEmailIgnoreCase("beto@cafe.com")).thenReturn(true);

        assertThatThrownBy(() -> equipeService.saveMembro(gestor,
                new MembroEquipeRequestDTO("Beto", " Beto@Cafe.com ", "senha-forte", PapelEquipe.ENTREGADOR)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BusinessExceptionMessage.EMAIL_ALREADY_EXISTS.getMessage());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Membro novo ganha o perfil do papel, o e-mail em minúsculas e a senha cifrada")
    void saveMembro_Valido_CriaComPerfilDoPapel() {
        final Perfil perfil = new Perfil();
        perfil.setNome(Perfil.ENTREGADOR);
        when(usuarioRepository.existsByEmailIgnoreCase("beto@cafe.com")).thenReturn(false);
        when(perfilRepository.findByNome(Perfil.ENTREGADOR)).thenReturn(Optional.of(perfil));
        when(passwordEncoder.encode("senha-forte")).thenReturn("cifrada");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        final MembroEquipeResponseDTO resposta = equipeService.saveMembro(gestor,
                new MembroEquipeRequestDTO(" Beto ", " Beto@Cafe.com ", "senha-forte", PapelEquipe.ENTREGADOR));

        final ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(salvo.capture());
        assertThat(salvo.getValue().getSenha()).isEqualTo("cifrada");
        assertThat(salvo.getValue().getEmail()).isEqualTo("beto@cafe.com");
        assertThat(salvo.getValue().getNome()).isEqualTo("Beto");
        assertThat(resposta.papel()).isEqualTo(PapelEquipe.ENTREGADOR);
        assertThat(resposta.status()).isEqualTo(StatusUsuario.ATIVO);
    }

    @Test
    @DisplayName("Membro de outro restaurante (ou o gestor) não é encontrado: a busca só enxerga os perfis de equipe do restaurante da sessão")
    void updateStatusMembro_MembroDeOutroRestauranteOuGestor_LancaNotFound() {
        when(usuarioRepository.findByIdAndRestauranteIdAndPerfilNomeIn(eq(membroId), eq(restauranteId), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> equipeService.updateStatusMembro(gestor, membroId, new StatusMembroEquipeRequestDTO(StatusUsuario.INATIVO)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BusinessExceptionMessage.NOT_FOUND.getMessage());

        @SuppressWarnings("unchecked")
        final ArgumentCaptor<Collection<String>> perfis = ArgumentCaptor.forClass(Collection.class);
        verify(usuarioRepository).findByIdAndRestauranteIdAndPerfilNomeIn(eq(membroId), eq(restauranteId), perfis.capture());
        assertThat(perfis.getValue()).containsExactlyInAnyOrder(Perfil.FUNCIONARIO_RESTAURANTE, Perfil.ENTREGADOR)
                .doesNotContain(Perfil.GESTOR_RESTAURANTE, Perfil.SUPER_ADMINISTRADOR);
    }

    @Test
    @DisplayName("O gestor não pode ser apagado pela equipe")
    void deleteMembro_Gestor_LancaNotFoundENaoApaga() {
        when(usuarioRepository.findByIdAndRestauranteIdAndPerfilNomeIn(eq(membroId), eq(restauranteId), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> equipeService.deleteMembro(gestor, membroId))
                .isInstanceOf(BusinessException.class)
                .hasMessage(BusinessExceptionMessage.NOT_FOUND.getMessage());
        verify(usuarioRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Desativar um membro da equipe muda o status")
    void updateStatusMembro_MembroDaEquipe_Desativa() {
        final Perfil perfil = new Perfil();
        perfil.setNome(Perfil.FUNCIONARIO_RESTAURANTE);
        final Usuario membro = new Usuario();
        membro.setPerfil(perfil);
        when(usuarioRepository.findByIdAndRestauranteIdAndPerfilNomeIn(eq(membroId), eq(restauranteId), any())).thenReturn(Optional.of(membro));

        final MembroEquipeResponseDTO resposta = equipeService.updateStatusMembro(gestor, membroId, new StatusMembroEquipeRequestDTO(StatusUsuario.INATIVO));

        assertThat(resposta.status()).isEqualTo(StatusUsuario.INATIVO);
        assertThat(resposta.papel()).isEqualTo(PapelEquipe.FUNCIONARIO);
    }
}
