package com.joutio.bff.share.application.port.in;

import com.joutio.bff.share.domain.model.ReadProfileSharePageQuery;
import com.joutio.bff.share.domain.query.SharePage;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire la page de partage du profil d'un joueur ({@code /go/p/…}). */
@PrimaryPort
public interface ReadProfileSharePageUseCase {

    /** La page ; un contenu non public ou illisible sert la page générique. */
    CompletableFuture<SharePage> profile(ReadProfileSharePageQuery query);
}
