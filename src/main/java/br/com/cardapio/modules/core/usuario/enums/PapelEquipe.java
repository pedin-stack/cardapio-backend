package br.com.cardapio.modules.core.usuario.enums;

import br.com.cardapio.modules.core.perfil.model.Perfil;

import java.util.Arrays;

/**
 * Papéis que o gestor cadastra na equipe do próprio restaurante, cada um ligado a um perfil fixo.
 * O gestor e o super admin não são papéis de equipe: não aparecem nem se alteram por aqui.
 */
public enum PapelEquipe {
    FUNCIONARIO(Perfil.FUNCIONARIO_RESTAURANTE),
    ENTREGADOR(Perfil.ENTREGADOR);

    private final String perfilNome;

    PapelEquipe(final String perfilNome) {
        this.perfilNome = perfilNome;
    }

    public String getPerfilNome() {
        return perfilNome;
    }

    /** Papel do perfil informado, ou {@code null} se o perfil não é de equipe. */
    public static PapelEquipe of(final String perfilNome) {
        return Arrays.stream(values()).filter(papel -> papel.perfilNome.equals(perfilNome)).findFirst().orElse(null);
    }
}
