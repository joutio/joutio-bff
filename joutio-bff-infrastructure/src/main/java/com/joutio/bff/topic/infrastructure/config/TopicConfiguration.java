package com.joutio.bff.topic.infrastructure.config;

import com.joutio.bff.topic.application.port.out.AuthorPort;
import com.joutio.bff.topic.application.port.out.MemberPremiumPort;
import com.joutio.bff.topic.application.port.out.PlayerReadPort;
import com.joutio.bff.topic.application.port.out.TopicReadPort;
import com.joutio.bff.topic.application.service.AuthorService;
import com.joutio.bff.topic.application.service.EditorQuestionService;
import com.joutio.bff.topic.application.service.MemberPremiumService;
import com.joutio.bff.topic.application.service.SuggestionService;
import com.joutio.bff.topic.application.service.TopicBrowsingService;
import com.joutio.bff.topic.domain.model.CreationLimits;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Câblage du contexte topic : plafonds de création ({@code joutio.creation.limits.*}, lus par l'état de l'auteur) et
 * services d'application, sans annotation Spring, déclarés en beans.
 */
@Configuration
@EnableConfigurationProperties(CreationLimitsProperties.class)
public class TopicConfiguration {

    @Bean
    public CreationLimits creationLimits(CreationLimitsProperties properties) {
        return properties.limits();
    }

    @Bean
    public AuthorService authorService(AuthorPort authors) {
        return new AuthorService(authors);
    }

    @Bean
    public MemberPremiumService memberPremiumService(MemberPremiumPort members) {
        return new MemberPremiumService(members);
    }

    @Bean
    public EditorQuestionService editorQuestionService(
            AuthorPort authors,
            TopicReadPort topics) {
        return new EditorQuestionService(authors, topics);
    }

    @Bean
    public SuggestionService suggestionService(TopicReadPort topics, PlayerReadPort players) {
        return new SuggestionService(topics, players);
    }

    @Bean
    public TopicBrowsingService topicBrowsingService(TopicReadPort topics, PlayerReadPort players) {
        return new TopicBrowsingService(topics, players);
    }
}
