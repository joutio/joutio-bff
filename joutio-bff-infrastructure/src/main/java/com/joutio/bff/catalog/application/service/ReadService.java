package com.joutio.bff.catalog.application.service;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.catalog.application.port.in.RunReadUseCase;
import com.joutio.bff.catalog.application.port.out.CatalogBusPort;
import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import org.jmolecules.ddd.annotation.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Catalogue des lectures ponctuelles du BFF : trouve la lecture déclarée et la lance chez le service propriétaire. */
@Service
public class ReadService implements RunReadUseCase {

    private final Map<String, QueryDeclaration<?>> reads = new HashMap<>();
    private final CatalogBusPort bus;

    public ReadService(List<QueryDeclaration<?>> reads, CatalogBusPort bus) {
        this.bus = bus;
        for (QueryDeclaration<?> read : reads) {
            if (this.reads.putIfAbsent(read.name(), read) != null) {
                throw new IllegalStateException("Duplicated read " + read.name());
            }
        }
    }

    @Override
    public QueryDeclaration<?> read(String name, SessionPlayer player) {
        QueryDeclaration<?> read = reads.get(name);
        if (read == null) {
            throw BffError.UNKNOWN_QUERY.problem().with("query", name);
        }
        if (read.adminOnly() && !player.admin()) {
            throw BffError.QUERY_FORBIDDEN.problem().with("query", name);
        }
        return read;
    }

    @Override
    public <P> CompletableFuture<Object> run(QueryDeclaration<P> read, SessionPlayer player, P params) {
        try {
            return bus.run(read, player, params);
        } catch (BffProblem problem) {
            return CompletableFuture.failedFuture(problem);
        }
    }
}
