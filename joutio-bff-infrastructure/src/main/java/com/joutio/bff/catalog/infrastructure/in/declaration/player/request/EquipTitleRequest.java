package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.player.domain.command.ProfileCustomizationCommand.EquipTitleCommand;
import com.joutio.bff.player.domain.model.TitleKey;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Corps de {@code update-equipped-title} : {@code titleKey} ({@code sujet:PALIER}) absente : ôte le titre porté. */
public record EquipTitleRequest(@Nullable String titleKey) {

    /** Une clé absente ou vide ôte le titre ; une clé mal formée est refusée par {@link TitleKey}. */
    public EquipTitleCommand toCommand(SessionPlayer player, Instant at) {
        return new EquipTitleCommand(player, TitleKey.of(titleKey), at);
    }
}
