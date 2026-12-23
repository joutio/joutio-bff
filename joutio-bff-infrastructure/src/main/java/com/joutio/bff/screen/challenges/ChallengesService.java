package com.joutio.bff.screen.challenges;

import com.joutio.bff.screen.shared.ChallengeSearches;
import com.joutio.bff.screen.shared.PlayerCard;
import com.joutio.bff.screen.shared.PlayerRooms;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.upstream.MatchmakingReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Lit l'écran Défis : la page des défis reçus, les défis envoyés, les défis acceptés des deux côtés, les salles et la
 * langue du joueur en parallèle, puis,
 * en un lot chacun, les profils des autres joueurs et les cartes des sujets.
 */
@Service
public class ChallengesService {

    private final MatchmakingReads matchmaking;
    private final PlayerReads players;
    private final TopicReads topics;

    public ChallengesService(MatchmakingReads matchmaking, PlayerReads players, TopicReads topics) {
        this.matchmaking = matchmaking;
        this.players = players;
        this.topics = topics;
    }

    public CompletableFuture<ChallengesScreen> screen(UserIdentifier playerId, ChallengesScreenRequest request) {
        PageRequest page = ScreenPages.of(request.page(), request.size());
        CompletableFuture<SearchResponse<Challenge>> received =
                matchmaking.challenges(ChallengeSearches.received(playerId, page));
        CompletableFuture<SearchResponse<Challenge>> sent = matchmaking.challenges(ChallengeSearches.sent(playerId));
        CompletableFuture<SearchResponse<Challenge>> acceptedReceived =
                matchmaking.challenges(ChallengeSearches.acceptedReceived(playerId));
        CompletableFuture<SearchResponse<Challenge>> acceptedSent =
                matchmaking.challenges(ChallengeSearches.acceptedSent(playerId));
        CompletableFuture<List<Room>> rooms = matchmaking.rooms(playerId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        return CompletableFuture.allOf(received, sent, acceptedReceived, acceptedSent, rooms, settings).thenCompose(_ -> {
            PlayerRooms mine = PlayerRooms.of(playerId, rooms.join());
            List<Challenge> accepted = Stream.concat(acceptedReceived.join().content().stream(),
                            acceptedSent.join().content().stream())
                    .sorted(Comparator.comparing(Challenge::updatedAt).reversed())
                    .toList();
            List<Challenge> challenges = Stream.of(received.join().content(), sent.join().content(), accepted)
                    .flatMap(List::stream)
                    .toList();
            return shown(playerId, challenges, mine, settings.join()).thenApply(shown -> ChallengesScreen.of(
                    playerId, received.join(), sent.join().content(), accepted, mine, shown.players(),
                    shown.topics()));
        });
    }

    /** Les joueurs et les sujets que ces défis et salons montrent, lus en un lot chacun. */
    private CompletableFuture<Shown> shown(UserIdentifier playerId, List<Challenge> challenges, PlayerRooms rooms,
                                           PlayerSettings settings) {
        CompletableFuture<List<PlayerProfile>> profiles =
                players.profiles(ChallengesScreen.opponentIds(playerId, challenges, rooms));
        CompletableFuture<List<TopicCard>> cards = topics.cardsByIds(ChallengesScreen.topicIds(challenges, rooms));
        return CompletableFuture.allOf(profiles, cards).thenApply(_ -> new Shown(
                PlayerCard.byId(profiles.join()),
                TopicItem.byId(cards.join(), settings.language())));
    }

    /** Les joueurs et les sujets qu'un écran Défis montre. */
    private record Shown(Map<String, PlayerCard> players, Map<String, TopicItem> topics) {
    }
}
