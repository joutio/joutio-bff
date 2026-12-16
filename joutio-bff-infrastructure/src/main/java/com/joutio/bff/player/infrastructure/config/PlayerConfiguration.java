package com.joutio.bff.player.infrastructure.config;

import com.joutio.bff.player.application.service.ProfileEditService;
import com.joutio.bff.player.application.service.UserBlockService;
import com.joutio.bff.player.domain.port.out.AvatarStylePort;
import com.joutio.bff.player.domain.port.out.PlayerProfileSnapshotPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du contexte player : ses services d'application, sans annotation Spring, déclarés en beans. */
@Configuration
public class PlayerConfiguration {

    @Bean
    public UserBlockService userBlockService(PlayerProfileSnapshotPort profiles) {
        return new UserBlockService(profiles);
    }

    @Bean
    public ProfileEditService profileEditService(PlayerProfileSnapshotPort profiles, AvatarStylePort avatarStyles) {
        return new ProfileEditService(profiles, avatarStyles);
    }
}
