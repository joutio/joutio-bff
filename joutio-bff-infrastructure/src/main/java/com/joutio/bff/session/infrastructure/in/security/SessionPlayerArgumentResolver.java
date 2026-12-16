package com.joutio.bff.session.infrastructure.in.security;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.account.application.port.in.ResolveSessionPlayerUseCase;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Optional;

/**
 * Le joueur connecté en paramètre d'un contrôleur : {@code SessionPlayer player} (requête authentifiée, sinon
 * {@code 401}), ou {@code Optional<SessionPlayer>} (route publique). Son jeton ({@link SessionTokens}) et son compte
 * suivi, par {@link ResolveSessionPlayerUseCase}, sans attente ({@link CurrentUserExistsFilter} a déjà attendu le
 * compte).
 */
@PrimaryAdapter
public class SessionPlayerArgumentResolver implements HandlerMethodArgumentResolver {

    private final ResolveSessionPlayerUseCase sessionPlayers;

    public SessionPlayerArgumentResolver(ResolveSessionPlayerUseCase sessionPlayers) {
        this.sessionPlayers = sessionPlayers;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getNestedParameterType() == SessionPlayer.class;
    }

    @Override
    public Object resolveArgument(MethodParameter parameter,
                                  ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest,
                                  WebDataBinderFactory binderFactory) {
        if (parameter.getParameterType() == Optional.class) {
            return SessionTokens.find().map(sessionPlayers::current);
        }
        return sessionPlayers.current(SessionTokens.require());
    }
}
