package com.joutio.bff.screen.player;

import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.MatchItem;
import com.joutio.bff.screen.shared.MatchRows;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.GameReads;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.HeadToHead;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.exception.PlayerProfileProblems;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.model.EquippedTitle;
import com.joutio.player.domain.query.PlayerBlock;
import com.joutio.player.domain.query.PlayerFollow;
import com.joutio.player.domain.query.PlayerPresence;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.DuelProgress;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lit la fiche d'un joueur : en parallèle son profil, sa présence, son Elo, la relation du lecteur, leur bilan et
 * leurs derniers duels, puis le sujet de son titre et les lignes d'historique en un lot. Un joueur sans profil est
 * refusé ({@code urn:joutio:profile:notFound}).
 */
@Service
public class PlayerService {

    private final PlayerReads players;
    private final ProgressionReads progression;
    private final GameReads games;
    private final TopicReads topics;
    private final MatchRows rows;

    public PlayerService(PlayerReads players,
                         ProgressionReads progression,
                         GameReads games,
                         TopicReads topics,
                         MatchRows rows) {
        this.players = players;
        this.progression = progression;
        this.games = games;
        this.topics = topics;
        this.rows = rows;
    }

    public CompletableFuture<PlayerScreen> screen(UserIdentifier readerId, String playerId) {
        UserIdentifier target = new UserIdentifier(playerId);
        CompletableFuture<PlayerSettings> settings = players.settings(readerId);
        CompletableFuture<@Nullable PlayerProfile> profile = players.profile(target);
        CompletableFuture<PlayerPresence> presence = players.presence(playerId);
        CompletableFuture<DuelProgress> duel = progression.duel(target);
        CompletableFuture<@Nullable PlayerFollow> follow = players.follow(readerId, playerId);
        CompletableFuture<@Nullable PlayerBlock> block = players.block(readerId.value(), playerId);
        CompletableFuture<HeadToHead> headToHead = games.headToHead(readerId, playerId);
        CompletableFuture<SearchResponse<Game>> recent = games.history(readerId.value(), recentAgainst(playerId));
        CompletableFuture<?> firstReads = CompletableFuture.allOf(settings, profile, presence, duel, follow, block,
                headToHead, recent);
        return firstReads.thenCompose(_ -> {
            PlayerProfile found = profile.join();
            if (found == null) {
                throw new PlayerProfileProblems.ProfileNotFoundProblem(new PlayerIdentifier(playerId));
            }
            Language language = settings.join().language();
            EquippedTitle worn = found.equippedTitle();
            CompletableFuture<Map<String, TopicItem>> named = topics
                    .cardsByIds(worn == null ? List.of() : List.of(worn.topicId().value()))
                    .thenApply(cards -> TopicItem.byId(cards, language));
            CompletableFuture<List<MatchItem>> lines = rows.of(recent.join().content(), readerId, language);
            return named.thenCombine(lines, (byId, matches) -> PlayerScreen.of(
                    found,
                    EquippedTitleItem.of(worn, byId),
                    duel.join(),
                    presence.join(),
                    follow.join() != null && follow.join().followed(),
                    block.join() != null && block.join().blocked(),
                    headToHead.join(),
                    matches));
        });
    }

    /** Les derniers duels du lecteur contre ce joueur. */
    private static SearchRequest recentAgainst(String playerId) {
        return SearchRules.of(
                List.of(SearchRules.equalTo("opponentId", playerId)),
                SearchRules.descending("createdAt"),
                0,
                PlayerScreen.RECENT_GAMES);
    }
}
