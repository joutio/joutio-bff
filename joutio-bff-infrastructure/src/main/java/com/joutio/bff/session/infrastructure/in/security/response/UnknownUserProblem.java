package com.joutio.bff.session.infrastructure.in.security.response;

/** Corps de la {@code 401 urn:joutio:authentification:unknownUser} : le compte du jeton n'existe plus. */
public record UnknownUserProblem(String type, String title, int status, String detail, String instance) {

    public static UnknownUserProblem at(String instance) {
        return new UnknownUserProblem(
                "urn:joutio:authentification:unknownUser",
                "Session invalide",
                401,
                "L'utilisateur associé à ce jeton n'existe plus. Veuillez vous reconnecter.",
                instance);
    }
}
