package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.TopicItem;
import org.jspecify.annotations.Nullable;

/** Nouveau sujet : le sujet publié qui porte déjà le nom saisi (sans accents ni casse, dans toute langue), s'il existe. */
public record NewTopicScreen(@Nullable TopicItem sameName) {
}
