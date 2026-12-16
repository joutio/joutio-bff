package com.joutio.bff.share.application.port.in;

import com.joutio.bff.share.domain.query.SharePage;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Lire le contenu public d'un lien {@code go.joutio.com}. Ne révèle jamais de donnée privée : un compte suspendu,
 * supprimé ou inconnu, un sujet non publié, une lecture en échec donnent la page générique.
 */
@PrimaryPort
public interface ReadSharePageUseCase {

    CompletableFuture<SharePage> profile(UserIdentifier userId);

    CompletableFuture<SharePage> topic(TopicIdentifier topicId);

    /** Invitation tant que le salon attend ses joueurs, sinon page « salon expiré ou introuvable ». */
    CompletableFuture<SharePage> room(RoomIdentifier roomId);
}
