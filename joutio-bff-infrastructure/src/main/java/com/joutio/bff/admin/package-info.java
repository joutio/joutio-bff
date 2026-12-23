/**
 * La console d'exploitation ({@code /api/admin}, {@code ROLE_ADMIN}) : un dossier par ressource administrée (comptes,
 * questions, sujets), avec son contrôleur, ses lectures composées (pseudonymes, avatars, noms de sujets) et ses
 * commandes. Le BFF ne juge rien : identity et theme appliquent leurs règles et refusent ce qui ne tient pas. Les
 * corrections d'une question passent par les actions de l'atelier, que theme ouvre au staff.
 */
package com.joutio.bff.admin;
