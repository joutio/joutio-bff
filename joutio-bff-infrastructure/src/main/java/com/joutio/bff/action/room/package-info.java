/**
 * Les actions d'une salle en REST : créer un salon partagé ou un entraînement, l'annuler, appeler l'absent. Chaque
 * route envoie la commande de matchmaking au nom du joueur connecté, et matchmaking juge. Entrer dans une salle et en
 * sortir ne sont pas des routes : l'abonnement au canal du salon en tient lieu.
 */
package com.joutio.bff.action.room;
