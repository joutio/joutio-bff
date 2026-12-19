/**
 * Les sessions STOMP des joueurs et leurs abonnements aux canaux de présence, rien d'autre : agrégat PlayerSessions
 * (entité SessionEntity), commandes et événements scellés, grâce de déconnexion et maintenance des instances. Les
 * autres contextes l'utilisent par ses cas d'usage et ses événements.
 */
package com.joutio.bff.session;
