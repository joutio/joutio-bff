package com.joutio.bff.topic.application.service;

import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.bff.topic.application.aggregate.AuthorAggregate;
import com.joutio.bff.topic.domain.port.in.PrepareRequesterUseCase;
import com.joutio.bff.topic.domain.port.out.AuthorPort;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Le {@link Requester} des commandes de theme, signé par {@link AuthorAggregate} : le joueur connecté avec son Premium
 * lu sans bloquer ; un administrateur ({@code ROLE_ADMIN}) agit en staff (avenant du 2026-12-02 de l'ADR 0002).
 */
@Service
public class RequesterService implements PrepareRequesterUseCase {

    private final AuthorPort authors;

    public RequesterService(AuthorPort authors) {
        this.authors = authors;
    }

    @Override
    public CompletableFuture<Requester> requester(Caller caller) {
        return authors.author(caller).thenApply(snapshot -> AuthorAggregate.from(snapshot).requester());
    }
}
