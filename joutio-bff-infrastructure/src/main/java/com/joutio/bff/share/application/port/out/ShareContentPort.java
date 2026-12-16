package com.joutio.bff.share.application.port.out;

import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.query.Topic;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/**
 * Les ressources que montre un lien de partage, lues chez leurs propriétaires (identity, player, theme, matchmaking).
 * Chaque futur porte {@code null} pour une ressource inconnue.
 */
@SecondaryPort
public interface ShareContentPort {

    CompletableFuture<UserStatus> userStatus(UserIdentifier userId);

    CompletableFuture<PlayerProfile> profile(PlayerIdentifier playerId);

    CompletableFuture<Topic> topic(TopicIdentifier topicId);

    CompletableFuture<Room> room(RoomIdentifier roomId);
}
