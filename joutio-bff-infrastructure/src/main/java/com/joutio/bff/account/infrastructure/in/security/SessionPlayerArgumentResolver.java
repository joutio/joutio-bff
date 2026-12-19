package com.joutio.bff.account.infrastructure.in.security;

import com.joutio.bff.account.application.port.in.ReadCurrentSessionPlayerUseCase;
import com.joutio.bff.account.domain.model.ReadCurrentSessionPlayerQuery;
import com.joutio.bff.account.domain.model.SessionCredentials;
import com.joutio.bff.account.domain.model.SessionPlayer;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.Clock;
import java.util.Optional;

/**
 * Le joueur connecté en paramètre d'un contrôleur : {@code SessionPlayer player} (requête authentifiée, sinon
 * {@code 401}), ou {@code Optional<SessionPlayer>} (route publique). Son jeton ({@link SessionTokens}) et son compte
 * suivi, par {@link ReadCurrentSessionPlayerUseCase}, sans attente ({@link CurrentUserExistsFilter} a déjà attendu le
 * compte).
 */
@PrimaryAdapter
public class SessionPlayerArgumentResolver implements HandlerMethodArgumentResolver {

    private final ReadCurrentSessionPlayerUseCase sessionPlayers;
    private final Clock clock;

    public SessionPlayerArgumentResolver(ReadCurrentSessionPlayerUseCase sessionPlayers, Clock clock) {
        this.sessionPlayers = sessionPlayers;
        this.clock = clock;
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
            return SessionTokens.find().map(this::current);
        }
        return current(SessionTokens.require());
    }

    private SessionPlayer current(SessionCredentials credentials) {
        return sessionPlayers.current(new ReadCurrentSessionPlayerQuery(credentials, clock.instant()));
    }
}
