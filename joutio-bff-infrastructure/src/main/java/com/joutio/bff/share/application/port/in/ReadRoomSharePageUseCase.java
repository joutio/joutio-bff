package com.joutio.bff.share.application.port.in;

import com.joutio.bff.share.domain.model.ReadRoomSharePageQuery;
import com.joutio.bff.share.domain.query.SharePage;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Lire la page de partage d'un salon ({@code /go/j/…}) : invitation tant qu'il attend ses joueurs. */
@PrimaryPort
public interface ReadRoomSharePageUseCase {

    /** La page ; un contenu non public ou illisible sert la page générique. */
    CompletableFuture<SharePage> room(ReadRoomSharePageQuery query);
}
