package com.joutio.bff.catalog.infrastructure.in.declaration.player.request;

import com.joutio.bff.player.domain.command.EquipTitleCommand;
import com.joutio.bff.player.domain.model.TitleKey;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;

/** Corps de {@code update-equipped-title} : {@code titleKey} ({@code sujet:PALIER}) absente : ôte le titre porté. */
public record EquipTitleRequest(@Nullable String titleKey) {

    /** Une clé absente ou vide ôte le titre ; une clé mal formée est refusée par {@link TitleKey}. */
    public EquipTitleCommand toCommand(String userId) {
        return new EquipTitleCommand(new PlayerIdentifier(userId), TitleKey.of(titleKey));
    }
}
