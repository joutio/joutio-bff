package com.joutio.bff.topic.domain.port.in;

import com.joutio.bff.shared.domain.model.Caller;
import com.joutio.theme.domain.model.Requester;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Préparer le {@link Requester} des commandes et lectures de theme, qui juge les droits. */
@PrimaryPort
public interface PrepareRequesterUseCase {

    /** Le joueur connecté et son Premium ; un administrateur agit en staff. */
    CompletableFuture<Requester> requester(Caller caller);
}
