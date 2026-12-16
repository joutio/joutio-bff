package com.joutio.bff.catalog.infrastructure.config;

import com.joutio.bff.catalog.application.service.CommandService;
import com.joutio.bff.catalog.application.service.QueryService;
import com.joutio.bff.catalog.application.service.ReadService;
import com.joutio.bff.catalog.domain.declaration.CommandDeclaration;
import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.domain.declaration.SubscribableQueryDeclaration;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Câblage du catalogue : ses services reçoivent les déclarations ({@code SubscribableQueryDeclaration}, {@code QueryDeclaration}, {@code CommandDeclaration}). */
@Configuration
public class CatalogConfiguration {

    @Bean
    public QueryService queryService(ObjectProvider<SubscribableQueryDeclaration<?>> queries, CatalogBusPort bus) {
        return new QueryService(queries.orderedStream().toList(), bus);
    }

    @Bean
    public ReadService readService(ObjectProvider<QueryDeclaration<?>> reads, CatalogBusPort bus) {
        return new ReadService(reads.orderedStream().toList(), bus);
    }

    @Bean
    public CommandService commandService(ObjectProvider<CommandDeclaration<?>> commands, CatalogBusPort bus) {
        return new CommandService(commands.orderedStream().toList(), bus);
    }
}
