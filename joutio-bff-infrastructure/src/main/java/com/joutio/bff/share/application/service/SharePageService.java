package com.joutio.bff.share.application.service;

import com.joutio.bff.share.application.port.in.ReadProfileSharePageUseCase;
import com.joutio.bff.share.application.port.in.ReadRoomSharePageUseCase;
import com.joutio.bff.share.application.port.in.ReadTopicSharePageUseCase;
import com.joutio.bff.share.application.port.out.ShareContentPort;
import com.joutio.bff.share.domain.model.ReadProfileSharePageQuery;
import com.joutio.bff.share.domain.model.ReadRoomSharePageQuery;
import com.joutio.bff.share.domain.model.ReadTopicSharePageQuery;
import com.joutio.bff.share.domain.model.ShareDefaultImage;
import com.joutio.bff.share.domain.model.SharePageKind;
import com.joutio.bff.share.domain.query.SharePage;
import com.joutio.identity.domain.query.UserStatus;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PlayerProfile;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Les pages des liens de partage : chaque lecture lit son contenu chez son propriétaire et le passe à la fabrique de
 * {@link SharePage}, qui juge ce qui est public ; une lecture en échec sert la page générique.
 */
@Service
public class SharePageService implements ReadProfileSharePageUseCase, ReadTopicSharePageUseCase, ReadRoomSharePageUseCase {

    private final ShareContentPort content;
    private final ShareDefaultImage defaultImage;

    public SharePageService(ShareContentPort content, ShareDefaultImage defaultImage) {
        this.content = content;
        this.defaultImage = defaultImage;
    }

    @Override
    public CompletableFuture<SharePage> profile(ReadProfileSharePageQuery query) {
        CompletableFuture<UserStatus> status = content.userStatus(query.userId());
        CompletableFuture<PlayerProfile> profile = content.profile(new PlayerIdentifier(query.userId().value()));
        return status.thenCombine(profile, (account, player) ->
                        SharePage.profile(query.userId(), account, player, query.at(), defaultImage))
                .exceptionally(_ -> SharePage.generic(SharePageKind.PROFILE, "/", defaultImage));
    }

    @Override
    public CompletableFuture<SharePage> topic(ReadTopicSharePageQuery query) {
        return content.topic(query.topicId())
                .thenApply(topic -> SharePage.topic(query.topicId(), topic, defaultImage))
                .exceptionally(_ -> SharePage.generic(SharePageKind.TOPIC, "/topics", defaultImage));
    }

    @Override
    public CompletableFuture<SharePage> room(ReadRoomSharePageQuery query) {
        return content.room(query.roomId())
                .thenApply(room -> SharePage.room(query.roomId(), room, defaultImage))
                .exceptionally(_ -> SharePage.room(query.roomId(), null, defaultImage));
    }
}
