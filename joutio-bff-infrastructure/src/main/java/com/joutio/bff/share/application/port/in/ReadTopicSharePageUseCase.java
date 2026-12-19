package com.joutio.bff.share.application.port.in;

import com.joutio.bff.share.domain.model.ReadTopicSharePageQuery;
import com.joutio.bff.share.domain.query.SharePage;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire la page de partage d'un sujet ({@code /go/t/…}). */
@PrimaryPort
public interface ReadTopicSharePageUseCase {

    /** La page ; un contenu non public ou illisible sert la page générique. */
    CompletableFuture<SharePage> topic(ReadTopicSharePageQuery query);
}
