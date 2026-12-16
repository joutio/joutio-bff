package com.joutio.bff.topic.application.port.in;

import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Préparer le {@link Requester} des commandes et lectures de theme, qui juge les droits. */
@PrimaryPort
public interface PrepareRequesterUseCase {

    /** Le joueur connecté et son Premium ; un administrateur agit en staff. */
    CompletableFuture<Requester> requester(SessionPlayer player);
}
