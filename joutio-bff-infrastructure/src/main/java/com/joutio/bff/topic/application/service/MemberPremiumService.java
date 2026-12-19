package com.joutio.bff.topic.application.service;

import com.joutio.bff.topic.application.port.in.ReadMemberPremiumUseCase;
import com.joutio.bff.topic.application.port.out.MemberPremiumPort;
import com.joutio.bff.topic.domain.model.ReadMemberPremiumQuery;
import org.jmolecules.ddd.annotation.Service;

import java.util.concurrent.CompletableFuture;

/** Le Premium d'un membre d'équipe ajouté ou promu : theme vérifie qu'un administrateur d'équipe l'a. */
@Service
public class MemberPremiumService implements ReadMemberPremiumUseCase {

    private final MemberPremiumPort members;

    public MemberPremiumService(MemberPremiumPort members) {
        this.members = members;
    }

    @Override
    public CompletableFuture<Boolean> premium(ReadMemberPremiumQuery query) {
        return members.premium(query.memberId());
    }
}
