package br.com.cardapio.modules.core.restaurante.service;

import br.com.cardapio.infrastructure.armazenamento.IArmazenamentoArquivoService;
import br.com.cardapio.infrastructure.armazenamento.IArmazenamentoVideoService;
import br.com.cardapio.modules.core.perfil.model.Perfil;
import br.com.cardapio.modules.core.perfil.repository.IPerfilRepository;
import br.com.cardapio.modules.core.restaurante.dto.response.RestauranteResponseDTO;
import br.com.cardapio.modules.core.restaurante.model.Restaurante;
import br.com.cardapio.modules.core.restaurante.repository.IRestauranteRepository;
import br.com.cardapio.modules.core.usuario.model.Usuario;
import br.com.cardapio.modules.core.usuario.repository.IUsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestauranteServiceTest {

    @Mock
    private IRestauranteRepository restauranteRepository;
    @Mock
    private IUsuarioRepository usuarioRepository;
    @Mock
    private IPerfilRepository perfilRepository;
    @Mock
    private IArmazenamentoArquivoService armazenamentoArquivoService;
    @Mock
    private IArmazenamentoVideoService armazenamentoVideoService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private RestauranteService restauranteService;

    @Test
    @DisplayName("O gestor do restaurante é buscado pelo perfil de gestor, não pelo primeiro usuário")
    void findRestauranteById_PedeOGestorPeloPerfil() {
        final UUID id = UUID.randomUUID();
        final Usuario gestor = new Usuario();
        gestor.setNome("Zé");
        gestor.setEmail("ze@cafe.com");
        when(restauranteRepository.findById(id)).thenReturn(Optional.of(new Restaurante()));
        when(usuarioRepository.findFirstByRestauranteIdAndPerfilNome(id, Perfil.GESTOR_RESTAURANTE)).thenReturn(Optional.of(gestor));

        final RestauranteResponseDTO resposta = restauranteService.findRestauranteById(id);

        assertThat(resposta.gestorNome()).isEqualTo("Zé");
        verify(usuarioRepository).findFirstByRestauranteIdAndPerfilNome(id, Perfil.GESTOR_RESTAURANTE);
    }
}
