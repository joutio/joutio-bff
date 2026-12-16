package com.joutio.bff.topic.application.service;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.topic.application.aggregate.AuthorAggregate;
import com.joutio.bff.topic.domain.port.in.PrepareRequesterUseCase;
import com.joutio.bff.topic.domain.port.in.ReadMemberPremiumUseCase;
import com.joutio.bff.topic.domain.port.out.AuthorPort;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Le {@link Requester} des commandes de theme, signé par {@link AuthorAggregate} : le joueur connecté avec son Premium
 * (résolu par le contexte session) ; le Premium d'un membre d'équipe est lu chez identity, sans bloquer ; un administrateur ({@code ROLE_ADMIN}) agit en staff (avenant du 2026-12-02 de l'ADR 0002).
 */
@Service
public class RequesterService implements PrepareRequesterUseCase, ReadMemberPremiumUseCase {

    private final AuthorPort authors;

    public RequesterService(AuthorPort authors) {
        this.authors = authors;
    }

    @Override
    public CompletableFuture<Requester> requester(SessionPlayer player) {
        return authors.author(player).thenApply(snapshot -> AuthorAggregate.from(snapshot).requester());
    }

    @Override
    public CompletableFuture<Boolean> premium(UserIdentifier memberId) {
        return authors.premium(memberId);
    }
}
