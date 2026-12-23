package com.joutio.bff.screen.challenges;

import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PlayerRooms;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * L'écran Défis : les défis reçus (paginés chez matchmaking) et envoyés, les défis acceptés jusqu'à leur purge, les
 * salons de défi et les salons partagés qui attendent leurs joueurs, les plus récents d'abord. Une ligne dont le joueur ou le sujet n'est pas encore lisible
 * (copie pas encore écrite) n'est pas montrée ; le décompte des reçus reste celui de matchmaking.
 */
public record ChallengesScreen(Counts counts,
                               SearchResponse<ChallengeItem> received,
                               List<ChallengeItem> sent,
                               List<AcceptedChallengeItem> accepted,
                               List<RoomItem> challengeRooms,
                               List<RoomItem> sharedRooms) {

    /** Les décomptes des onglets. */
    public record Counts(long received, int sent, int rooms) {
    }

    public ChallengesScreen {
        sent = List.copyOf(sent);
        accepted = List.copyOf(accepted);
        challengeRooms = List.copyOf(challengeRooms);
        sharedRooms = List.copyOf(sharedRooms);
    }

    public static ChallengesScreen of(UserIdentifier me,
                                      SearchResponse<Challenge> receivedPage,
                                      List<Challenge> sentChallenges,
                                      List<Challenge> acceptedChallenges,
                                      PlayerRooms rooms,
                                      Map<String, PlayerCard> players,
                                      Map<String, TopicItem> topics) {
        SearchResponse<ChallengeItem> received = received(me, receivedPage, players, topics);
        List<ChallengeItem> sent = sentChallenges.stream()
                .flatMap(challenge -> item(me, challenge, true, players, topics).stream())
                .toList();
        List<AcceptedChallengeItem> accepted = acceptedChallenges.stream()
                .flatMap(challenge -> accepted(me, challenge, players, topics).stream())
                .toList();
        List<RoomItem> challengeRooms = rooms(rooms, rooms.challengeRooms(), players, topics);
        List<RoomItem> sharedRooms = rooms(rooms, rooms.sharedRooms(), players, topics);
        Counts counts = new Counts(received.totalElements(), sent.size(), challengeRooms.size() + sharedRooms.size());
        return new ChallengesScreen(counts, received, sent, accepted, challengeRooms, sharedRooms);
    }

    /** Une page des défis reçus, à la pagination de matchmaking. */
    private static SearchResponse<ChallengeItem> received(UserIdentifier me,
                                                         SearchResponse<Challenge> page,
                                                         Map<String, PlayerCard> players,
                                                         Map<String, TopicItem> topics) {
        List<ChallengeItem> content = page.content().stream()
                .flatMap(challenge -> item(me, challenge, false, players, topics).stream())
                .toList();
        return new SearchResponse<>(content, page.pageNumber(), page.pageSize(), page.totalElements(), page.totalPages(),
                page.sorts(), page.first(), page.last(), content.isEmpty());
    }

    /** Les autres joueurs de ces défis et salons, à lire en un lot. */
    public static Set<String> opponentIds(UserIdentifier me, List<Challenge> challenges, PlayerRooms rooms) {
        Set<String> ids = new LinkedHashSet<>();
        challenges.forEach(challenge -> ids.add(opponentOf(me, challenge)));
        rooms.all().forEach(room -> rooms.opponentOf(room).ifPresent(ids::add));
        return ids;
    }

    /** Les sujets de ces défis et salons, à lire en un lot. */
    public static Set<String> topicIds(List<Challenge> challenges, PlayerRooms rooms) {
        Set<String> ids = new LinkedHashSet<>();
        challenges.forEach(challenge -> ids.add(challenge.topicId().value()));
        rooms.all().forEach(room -> ids.add(room.topicId().value()));
        return ids;
    }

    /** L'autre joueur du défi : l'auteur d'un défi reçu, l'adversaire d'un défi envoyé. */
    private static String opponentOf(UserIdentifier me, Challenge challenge) {
        if (challenge.challengerId().value().equals(me.value())) {
            return challenge.opponentId().value();
        }
        return challenge.challengerId().value();
    }

    private static Optional<ChallengeItem> item(UserIdentifier me, Challenge challenge, boolean sent,
                                                Map<String, PlayerCard> players, Map<String, TopicItem> topics) {
        PlayerCard opponent = players.get(opponentOf(me, challenge));
        TopicItem topic = topics.get(challenge.topicId().value());
        if (opponent == null || topic == null) {
            return Optional.empty();
        }
        return Optional.of(new ChallengeItem(
                challenge.challengeId().value(),
                opponent,
                topic,
                challenge.sourceGameId() != null,
                challenge.createdAt(),
                challenge.expiresAt(),
                sent ? challenge.remindableAt() : null));
    }

    private static Optional<AcceptedChallengeItem> accepted(UserIdentifier me, Challenge challenge,
                                                            Map<String, PlayerCard> players,
                                                            Map<String, TopicItem> topics) {
        PlayerCard opponent = players.get(opponentOf(me, challenge));
        TopicItem topic = topics.get(challenge.topicId().value());
        if (opponent == null || topic == null) {
            return Optional.empty();
        }
        String roomId = null;
        if (challenge.roomId() != null) {
            roomId = challenge.roomId().value();
        }
        return Optional.of(new AcceptedChallengeItem(
                challenge.challengeId().value(),
                opponent,
                topic,
                challenge.sourceGameId() != null,
                challenge.challengerId().value().equals(me.value()),
                challenge.status(),
                roomId));
    }

    private static List<RoomItem> rooms(PlayerRooms mine, List<Room> rooms,
                                        Map<String, PlayerCard> players, Map<String, TopicItem> topics) {
        return rooms.stream()
                .flatMap(room -> room(mine, room, players, topics).stream())
                .toList();
    }

    private static Optional<RoomItem> room(PlayerRooms mine, Room room,
                                           Map<String, PlayerCard> players, Map<String, TopicItem> topics) {
        TopicItem topic = topics.get(room.topicId().value());
        Optional<String> opponentId = mine.opponentOf(room);
        PlayerCard opponent = opponentId.map(players::get).orElse(null);
        if (topic == null || (opponentId.isPresent() && opponent == null)) {
            return Optional.empty();
        }
        return Optional.of(new RoomItem(room.roomId().value(), room.origin(), topic, opponent, room.expiresAt()));
    }
}
