package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.PlayerRows;
import com.joutio.bff.screen.shared.ScreenPages;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.bff.shared.domain.model.SearchRules;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import com.joutio.player.domain.query.PlayerProfile;
import com.joutio.player.domain.query.PlayerSettings;
import com.joutio.theme.domain.query.CreationQuota;
import com.joutio.theme.domain.query.TopicCard;
import com.joutio.theme.domain.query.WorkshopTopic;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Lit Mes sujets, Nouveau sujet, Mon sujet et l'Équipe : les droits viennent de theme, les joueurs de player. */
@Service
public class WorkshopService {

    private final TopicReads topics;
    private final PlayerReads players;
    private final PlayerRows playerRows;

    public WorkshopService(TopicReads topics, PlayerReads players, PlayerRows playerRows) {
        this.topics = topics;
        this.players = players;
        this.playerRows = playerRows;
    }

    public CompletableFuture<WorkshopScreen> screen(UserIdentifier playerId, WorkshopScreenRequest request) {
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<CreationQuota> quota = topics.creationQuota(playerId);
        CompletableFuture<List<WorkshopTopic>> todo = topics.workshopTodo(playerId);
        CompletableFuture<SearchResponse<WorkshopTopic>> page = topics.workshopTopics(playerId, SearchRules.of(
                List.of(), SearchRules.descending("updatedAt"), ScreenPages.of(request.page(), request.size())));
        return CompletableFuture.allOf(settings, quota, todo, page).thenApply(_ -> {
            Language language = settings.join().language();
            return new WorkshopScreen(
                    CreationQuotaItem.of(quota.join()),
                    todo.join().stream().map(topic -> WorkshopTopicItem.of(topic, language)).toList(),
                    page.join().map(topic -> WorkshopTopicItem.of(topic, language)));
        });
    }

    public CompletableFuture<NewTopicScreen> newTopic(UserIdentifier playerId, NewTopicScreenRequest request) {
        CompletableFuture<PlayerSettings> settings = players.settings(playerId);
        CompletableFuture<TopicCard> sameName = topics.publishedTopicNamed(request.name());
        return settings.thenCombine(sameName, (found, card) -> {
            if (card == null) {
                return new NewTopicScreen(null);
            }
            return new NewTopicScreen(TopicItem.of(card, found.language()));
        });
    }

    public CompletableFuture<WorkshopTopicScreen> topic(UserIdentifier playerId, String topicId) {
        return topics.workshopTopic(topicId, playerId).thenCompose(workshop -> membersOf(workshop)
                .thenApply(members -> WorkshopTopicScreen.of(workshop, members)));
    }

    public CompletableFuture<TeamScreen> team(UserIdentifier playerId, String topicId) {
        return topics.workshopTopic(topicId, playerId).thenCompose(workshop -> membersOf(workshop)
                .thenApply(members -> new TeamScreen(workshop.actions(), members)));
    }

    /**
     * Les joueurs à inviter : les suggestions de player par pseudonyme, sans les membres, {@link TeamCandidatesScreen#LIMIT}
     * au plus. La lecture du sujet refuse qui n'est pas de l'équipe.
     */
    public CompletableFuture<TeamCandidatesScreen> candidates(UserIdentifier playerId, String topicId,
                                                              TeamCandidatesScreenRequest request) {
        return topics.workshopTopic(topicId, playerId).thenCompose(workshop -> {
            List<String> members = TeamMemberItem.idsOf(workshop.topic().team());
            return players.suggestions(request.q(), TeamCandidatesScreen.LIMIT + members.size())
                    .thenCompose(found -> {
                        List<String> outsiders = found.stream()
                                .map(profile -> profile.playerId().value())
                                .filter(id -> !members.contains(id))
                                .limit(TeamCandidatesScreen.LIMIT)
                                .toList();
                        return playerRows.of(outsiders);
                    })
                    .thenApply(TeamCandidatesScreen::new);
        });
    }

    private CompletableFuture<List<TeamMemberItem>> membersOf(WorkshopTopic workshop) {
        CompletableFuture<List<PlayerProfile>> profiles = players.profiles(TeamMemberItem.idsOf(workshop.topic().team()));
        return profiles.thenApply(found -> TeamMemberItem.of(workshop.topic().team(), found));
    }
}
