package com.joutio.bff.topic.infrastructure.config;

import com.joutio.bff.topic.application.service.EditorQuestionService;
import com.joutio.bff.topic.application.service.RequesterService;
import com.joutio.bff.topic.application.service.SuggestionService;
import com.joutio.bff.topic.application.service.TopicAuthoringService;
import com.joutio.bff.topic.application.service.TopicBrowsingService;
import com.joutio.bff.topic.application.service.TopicQuotaService;
import com.joutio.bff.topic.domain.model.CreationLimits;
import com.joutio.bff.topic.application.port.in.PrepareRequesterUseCase;
import com.joutio.bff.topic.application.port.out.AuthorPort;
import com.joutio.bff.topic.application.port.out.PlayerReadPort;
import com.joutio.bff.topic.application.port.out.TopicReadPort;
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
    public RequesterService requesterService(AuthorPort authors) {
        return new RequesterService(authors);
    }

    @Bean
    public TopicAuthoringService topicAuthoringService(AuthorPort authors) {
        return new TopicAuthoringService(authors);
    }

    @Bean
    public TopicQuotaService topicQuotaService(AuthorPort authors) {
        return new TopicQuotaService(authors);
    }

    @Bean
    public EditorQuestionService editorQuestionService(
            PrepareRequesterUseCase requesters,
            TopicReadPort topics) {
        return new EditorQuestionService(requesters, topics);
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
