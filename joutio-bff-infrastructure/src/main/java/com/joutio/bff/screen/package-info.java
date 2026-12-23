/**
 * Les écrans : un dossier par écran (contrôleur, service qui lance ses lectures en parallèle, record prêt à afficher
 * et son assemblage pur), et {@code shared} pour les blocs que plusieurs écrans montrent. Un écran ne fait que lire,
 * par {@code upstream} ({@code docs/backend/decisions/0005-ecrans-assembles-par-le-bff.md}).
 */
package com.joutio.bff.screen;
