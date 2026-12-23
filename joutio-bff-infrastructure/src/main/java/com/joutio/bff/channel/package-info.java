/**
 * Ce que déclenche l'abonnement à l'écran d'une partie ({@link com.joutio.bff.channel.ScreenChannel} : salon,
 * recherche, arène) :
 * <ul>
 *   <li>le canal de jeu ({@link com.joutio.bff.channel.ScreenChannels}) : chaque changement du record du service est
 *   poussé au joueur sous la forme de l'état de l'écran, à sa version. Abonnements par pod, par joueur et par écran,
 *   comptés par références, sans rien rejouer : l'écran vient d'être lu ;</li>
 *   <li>la présence ({@link com.joutio.bff.channel.RoomPresence}) : s'abonner au salon, c'est y entrer, s'en désabonner
 *   c'est en sortir ; quitter l'écran d'une recherche l'annule.</li>
 * </ul>
 * Les états poussés sont ceux des écrans ({@code screen}), que ce paquet lit.
 */
package com.joutio.bff.channel;
