package com.joutio.bff.player.application.service;

import com.joutio.bff.player.application.aggregate.PlayerProfileAggregate;
import com.joutio.bff.player.domain.command.EquipTitleCommand;
import com.joutio.bff.player.domain.command.UpdateAvatarCommand;
import com.joutio.bff.player.domain.model.AvatarStyle;
import com.joutio.bff.player.domain.port.in.EquipTitleUseCase;
import com.joutio.bff.player.domain.port.in.UpdateAvatarUseCase;
import com.joutio.bff.player.domain.port.out.AvatarStylePort;
import com.joutio.bff.player.domain.port.out.PlayerProfileSnapshotPort;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerAvatarCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerEquippedTitleCommand;
import com.joutio.player.domain.model.AvatarOptions;
import org.jmolecules.ddd.annotation.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Prépare les commandes du profil que player ne peut pas juger seul ({@code update-avatar},
 * {@code update-equipped-title}) : l'état du profil est lu chez ses propriétaires, {@link PlayerProfileAggregate}
 * décide et rédige la commande.
 */
@Service
public class ProfileEditService implements UpdateAvatarUseCase, EquipTitleUseCase {

    private final PlayerProfileSnapshotPort profiles;
    private final AvatarStylePort avatarStyles;

    public ProfileEditService(PlayerProfileSnapshotPort profiles, AvatarStylePort avatarStyles) {
        this.profiles = profiles;
        this.avatarStyles = avatarStyles;
    }

    @Override
    public CompletableFuture<UpdatePlayerAvatarCommand> update(UpdateAvatarCommand command) {
        AvatarOptions options = command.avatarOptions();
        Optional<AvatarStyle> style = Optional.ofNullable(options).flatMap(avatarStyles::styleOf);
        return profiles.snapshot(command.playerId()).thenApply(snapshot ->
                PlayerProfileAggregate.from(snapshot).changeAvatar(
                        options,
                        style,
                        command.player().premium(),
                        Instant.now()));
    }

    @Override
    public CompletableFuture<UpdatePlayerEquippedTitleCommand> equip(EquipTitleCommand command) {
        return profiles.snapshot(command.playerId()).thenApply(snapshot ->
                PlayerProfileAggregate.from(snapshot).equipTitle(command.title(), Instant.now()));
    }
}
