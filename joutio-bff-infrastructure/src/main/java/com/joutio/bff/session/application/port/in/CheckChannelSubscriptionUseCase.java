package com.joutio.bff.session.application.port.in;

import com.joutio.bff.session.domain.model.CheckChannelSubscriptionQuery;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/** Savoir si un joueur a encore un écran ouvert : une de ses sessions tient le canal de présence. */
@PrimaryPort
public interface CheckChannelSubscriptionUseCase {

    boolean isSubscribed(CheckChannelSubscriptionQuery query);
}
