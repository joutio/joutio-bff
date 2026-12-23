package com.joutio.bff.action.workshop;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.upstream.ProjectionWatch;
import com.joutio.bff.upstream.TopicReads;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.theme.domain.command.TopicCommand;
import com.joutio.theme.domain.identifier.PlayerIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import com.joutio.theme.domain.model.TopicUnpublishReason;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/topics} — un sujet de l'atelier et son équipe, au nom du joueur connecté : un champ par ressource, la
 * publication, les membres. Theme juge les droits (rôle, Premium, gel, statut) et les valeurs.
 */
@RestController
@RequestMapping("/api/topics")
public class TopicWorkshopController {

    private final CommandGateway commands;
    private final TopicReads topics;

    public TopicWorkshopController(CommandGateway commands, TopicReads topics) {
        this.commands = commands;
        this.topics = topics;
    }

    /**
     * Crée un sujet brouillon ; {@code Location} désigne l'écran Mon sujet, lisible dès la réponse : elle attend que
     * theme ait projeté le sujet ({@code joutio.projection-grace}).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompletableFuture<ResponseEntity<TopicCreated>> create(@Valid @RequestBody CreateTopicRequest request,
                                                                  SessionPlayer player) {
        TopicIdentifier topicId = new TopicIdentifier(UUID.randomUUID().toString());
        ProjectionWatch projection = topics.createdWorkshopTopic(player.userId(), topicId);
        return projection.after(send(request.toCommand(topicId, player))).thenApply(_ -> ResponseEntity
                .created(URI.create("/api/screens/workshop/" + topicId.value()))
                .body(TopicCreated.of(topicId)));
    }

    @PutMapping("/{topicId}/names/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> name(@PathVariable String topicId, @PathVariable Language language,
                                        @Valid @RequestBody UpdateTopicNameRequest request, SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), language, playerOf(player)));
    }

    @PutMapping("/{topicId}/descriptions/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> description(@PathVariable String topicId, @PathVariable Language language,
                                               @Valid @RequestBody UpdateTopicDescriptionRequest request,
                                               SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), language, playerOf(player)));
    }

    @DeleteMapping("/{topicId}/descriptions/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> clearDescription(@PathVariable String topicId, @PathVariable Language language,
                                                    SessionPlayer player) {
        return send(new TopicCommand.UpdateTopicDescriptionCommand(new TopicIdentifier(topicId), playerOf(player),
                language, null));
    }

    @PutMapping("/{topicId}/titles/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> titles(@PathVariable String topicId, @PathVariable Language language,
                                          @Valid @RequestBody UpdateTopicTitlesRequest request, SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), language, playerOf(player)));
    }

    @PutMapping("/{topicId}/category")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> category(@PathVariable String topicId,
                                            @Valid @RequestBody UpdateTopicCategoryRequest request,
                                            SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), playerOf(player)));
    }

    @PutMapping("/{topicId}/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> banner(@PathVariable String topicId,
                                          @Valid @RequestBody UpdateTopicBannerRequest request, SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), playerOf(player)));
    }

    @DeleteMapping("/{topicId}/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> clearBanner(@PathVariable String topicId, SessionPlayer player) {
        return send(new TopicCommand.UpdateTopicBannerCommand(new TopicIdentifier(topicId), playerOf(player), null));
    }

    @PutMapping("/{topicId}/pictogram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> pictogram(@PathVariable String topicId,
                                             @Valid @RequestBody UpdateTopicPictogramRequest request,
                                             SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), playerOf(player)));
    }

    @DeleteMapping("/{topicId}/pictogram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> clearPictogram(@PathVariable String topicId, SessionPlayer player) {
        return send(new TopicCommand.UpdateTopicPictogramCommand(new TopicIdentifier(topicId), playerOf(player),
                null));
    }

    /** Publie un brouillon : theme vérifie les questions jouables et le plafond de sujets publiés. */
    @PutMapping("/{topicId}/publication")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> publish(@PathVariable String topicId, SessionPlayer player) {
        return send(new TopicCommand.PublishTopicCommand(new TopicIdentifier(topicId), playerOf(player)));
    }

    /** Retire un sujet publié, à la demande de son équipe. */
    @DeleteMapping("/{topicId}/publication")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> unpublish(@PathVariable String topicId, SessionPlayer player) {
        return send(new TopicCommand.UnpublishTopicCommand(new TopicIdentifier(topicId), playerOf(player),
                TopicUnpublishReason.AUTHOR_REQUEST));
    }

    /** Supprime un brouillon. */
    @DeleteMapping("/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> delete(@PathVariable String topicId, SessionPlayer player) {
        return send(new TopicCommand.DeleteTopicCommand(new TopicIdentifier(topicId), playerOf(player)));
    }

    @PostMapping("/{topicId}/members")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> addMember(@PathVariable String topicId,
                                             @Valid @RequestBody AddTopicMemberRequest request, SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), playerOf(player)));
    }

    @PutMapping("/{topicId}/members/{memberId}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> memberRole(@PathVariable String topicId, @PathVariable String memberId,
                                              @Valid @RequestBody UpdateTopicMemberRoleRequest request,
                                              SessionPlayer player) {
        return send(request.toCommand(new TopicIdentifier(topicId), playerOf(player), new PlayerIdentifier(memberId)));
    }

    @DeleteMapping("/{topicId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> removeMember(@PathVariable String topicId, @PathVariable String memberId,
                                                SessionPlayer player) {
        return send(new TopicCommand.RemoveTopicMemberCommand(new TopicIdentifier(topicId), playerOf(player),
                new PlayerIdentifier(memberId)));
    }

    private CompletableFuture<Void> send(TopicCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    /** Le joueur connecté, tel que theme le nomme. */
    private static PlayerIdentifier playerOf(SessionPlayer player) {
        return new PlayerIdentifier(player.userId().value());
    }
}
