package com.joutio.bff.player.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.joutio.bff.player.FakePlayerProfileSnapshotPort;
import com.joutio.bff.player.domain.command.EquipTitleCommand;
import com.joutio.bff.player.domain.command.UpdateAvatarCommand;
import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.bff.player.infrastructure.out.avatar.AvatarStyleAdapter;
import com.joutio.bff.session.TestSessions;
import com.joutio.bff.session.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.model.AvatarOptions;
import com.joutio.progression.domain.identifier.TopicIdentifier;
import com.joutio.progression.domain.model.MasteryTier;
import com.joutio.progression.domain.model.PlayerTitle;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletionException;

import static com.joutio.bff.shared.domain.exception.ProblemConditions.problem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Le style est lu dans les options, l'état du profil chez ses propriétaires, puis l'agrégat décide. */
class ProfileEditServiceTest {

    private static final SessionPlayer PLAYER = TestSessions.player("u1");

    private final FakePlayerProfileSnapshotPort profiles = new FakePlayerProfileSnapshotPort();
    private final ProfileEditService edits =
            new ProfileEditService(profiles, new AvatarStyleAdapter(new ObjectMapper()));

    @Test
    void the_style_named_in_the_options_is_checked_against_the_profile() {
        profiles.micahRewarded = true;

        UpdatePlayerAvatarCommand command =
                edits.update(new UpdateAvatarCommand(PLAYER, new AvatarOptions("{\"style\":\"micah\"}"))).join();

        assertThat(command.avatarOptions()).isEqualTo(new AvatarOptions("{\"style\":\"micah\"}"));
        assertThatThrownBy(() -> edits.update(new UpdateAvatarCommand(PLAYER, new AvatarOptions("{\"style\":\"lorelei\"}"))).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.PREMIUM_REQUIRED));
    }

    @Test
    void malformed_avatar_options_are_refused() {
        assertThatThrownBy(() -> edits.update(new UpdateAvatarCommand(PLAYER, new AvatarOptions("not-json"))).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.INVALID_AVATAR_OPTIONS));
    }

    @Test
    void clearing_the_avatar_is_always_allowed() {
        UpdatePlayerAvatarCommand command = edits.update(new UpdateAvatarCommand(PLAYER, null)).join();

        assertThat(command.avatarOptions()).isNull();
    }

    @Test
    void an_earned_title_can_be_worn_and_another_is_refused() {
        profiles.unlockedTitles.add(new PlayerTitle(new TopicIdentifier("topic-1"), MasteryTier.OR));

        UpdatePlayerEquippedTitleCommand command =
                edits.equip(new EquipTitleCommand(PLAYER.playerId(), new TitleKey("topic-1:OR"))).join();

        assertThat(command.equippedTitle()).isNotNull();
        assertThatThrownBy(() -> edits.equip(new EquipTitleCommand(PLAYER.playerId(), new TitleKey("topic-1:PLATINE"))).join())
                .isInstanceOf(CompletionException.class)
                .cause().is(problem(BffError.TITLE_NOT_EARNED));
    }
}
