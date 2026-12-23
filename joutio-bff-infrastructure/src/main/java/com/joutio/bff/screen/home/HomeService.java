package com.joutio.bff.screen.home;

import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.ProgressionReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.progression.domain.query.Activity;
import com.joutio.progression.domain.query.DuelProgress;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.TopicCard;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Lit l'Accueil en parallèle : profil, réglages (langue), duel, série, tendances et nouveautés. */
@Service
public class HomeService {

    /** Les derniers sujets publiés. */
    private static final SearchRequest FRESH = SearchRules.of(
            List.of(SearchRules.equalTo("status", TopicStatus.PUBLISHED.name())),
            SearchRules.descending("freshAt"),
            0,
            HomeScreen.RAIL_SIZE);

    private final PlayerReads players;
    private final ProgressionReads progression;
    private final TopicReads topics;
    private final Clock clock;

    public HomeService(PlayerReads players, ProgressionReads progression, TopicReads topics, Clock clock) {
        this.players = players;
        this.progression = progression;
        this.topics = topics;
        this.clock = clock;
    }

    public CompletableFuture<HomeScreen> screen(UserIdentifier playerId, boolean premium) {
        LocalDate today = LocalDate.now(clock);
        CompletableFuture<PlayerProfile> profile = players.profile(playerId);
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<DuelProgress> duel = progression.duel(playerId);
        CompletableFuture<Activity> activity = progression.activity(playerId, today, today);
        CompletableFuture<List<TopicCard>> trending = topics.trending(HomeScreen.RAIL_SIZE);
        CompletableFuture<List<TopicCard>> fresh = topics.cards(FRESH).thenApply(SearchResponse::content);
        return CompletableFuture.allOf(profile, settings, duel, activity, trending, fresh)
                .thenApply(_ -> HomeScreen.of(
                        profile.join(),
                        premium,
                        settings.join(),
                        duel.join(),
                        activity.join(),
                        trending.join(),
                        fresh.join()));
    }
}
