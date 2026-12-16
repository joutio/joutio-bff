package com.joutio.bff.moderation.infrastructure.out.identity;

import com.joutio.bff.moderation.application.port.out.AdminUserPort;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Le catalogue des comptes par le bus de requêtes ({@code GetAdminUserPageQuery}). */
@Component
@SecondaryAdapter
public class AdminUserAdapter implements AdminUserPort {

    private final QueryGateway queryGateway;

    public AdminUserAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<SearchResponse<AdminUser>> search(UserQuery.GetAdminUserPageQuery query) {
        return queryGateway.query(query, QueryResponseTypes.searchResponseOf(AdminUser.class));
    }
}
