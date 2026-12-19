package com.joutio.bff.player.infrastructure.config;

import com.joutio.bff.player.application.handler.event.SessionEventHandler;
import com.joutio.bff.player.application.port.in.MarkPlayerOfflineUseCase;
import com.joutio.bff.player.application.port.in.MarkPlayerOnlineUseCase;
import com.joutio.bff.player.application.port.out.AvatarStylePort;
import com.joutio.bff.player.application.port.out.PlayerBlockPort;
import com.joutio.bff.player.application.port.out.PlayerPresencePort;
import com.joutio.bff.player.application.port.out.ProfileCustomizationPort;
import com.joutio.bff.player.application.service.PlayerBlockService;
import com.joutio.bff.player.application.service.PlayerPresenceService;
import com.joutio.bff.player.application.service.ProfileEditService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Câblage du contexte player : ses services d'application et son handler des événements de session, sans annotation
 * Spring, déclarés en beans.
 */
@Configuration
public class PlayerConfiguration {

    @Bean
    public PlayerBlockService playerBlockService(PlayerBlockPort blocks) {
        return new PlayerBlockService(blocks);
    }

    @Bean
    public ProfileEditService profileEditService(ProfileCustomizationPort customizations, AvatarStylePort avatarStyles) {
        return new ProfileEditService(customizations, avatarStyles);
    }

    @Bean
    public PlayerPresenceService playerPresenceService(PlayerPresencePort presence) {
        return new PlayerPresenceService(presence);
    }

    @Bean
    public SessionEventHandler playerSessionEventHandler(MarkPlayerOnlineUseCase online,
                                                         MarkPlayerOfflineUseCase offline) {
        return new SessionEventHandler(online, offline);
    }
}
