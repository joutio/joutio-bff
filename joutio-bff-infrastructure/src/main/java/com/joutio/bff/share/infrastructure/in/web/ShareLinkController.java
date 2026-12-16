package com.joutio.bff.share.infrastructure.in.web;

import com.joutio.bff.share.application.port.in.ReadSharePageUseCase;
import com.joutio.bff.share.domain.query.SharePage;
import com.joutio.bff.share.infrastructure.config.ShareProperties;
import com.joutio.bff.share.infrastructure.in.web.response.AppleAppSiteAssociation;
import com.joutio.bff.share.infrastructure.in.web.response.AssetLink;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.theme.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Surface **publique** de {@code go.joutio.com} ({@code design/specs/screens/partage.md} § 2-3). L'ingress préfixe
 * les chemins par {@code /go} ; {@code /.well-known/*} est servi tel quel.
 *
 * <ul>
 *   <li>{@code /go/{p|t|j}/{id}} : page légère avec aperçu Open Graph, puis redirection selon l'appareil.</li>
 *   <li>{@code /.well-known/apple-app-site-association} et {@code assetlinks.json} : déclarations Universal Links et
 *       App Links (l'app installée ouvre ces liens sans passer par la page).</li>
 * </ul>
 */
@RestController
@PrimaryAdapter
public class ShareLinkController {

    /** Identifiants acceptés dans un chemin : aucune balise ni guillemet ne peut atteindre la page. */
    private static final Pattern ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");
    private static final MediaType HTML = new MediaType("text", "html", StandardCharsets.UTF_8);
    private static final CacheControl PUBLIC_FIVE_MINUTES = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();
    private static final CacheControl ONE_HOUR = CacheControl.maxAge(Duration.ofHours(1));

    private final ReadSharePageUseCase readSharePage;
    private final ShareProperties properties;
    private final SharePageRenderer renderer;

    public ShareLinkController(ReadSharePageUseCase readSharePage, ShareProperties properties) {
        this.readSharePage = readSharePage;
        this.properties = properties;
        this.renderer = new SharePageRenderer(properties);
    }

    @GetMapping("/go/p/{userId}")
    public CompletableFuture<ResponseEntity<String>> profile(@PathVariable String userId) {
        return render(userId,
                "p",
                id -> readSharePage.profile(new UserIdentifier(id)),
                PUBLIC_FIVE_MINUTES);
    }

    @GetMapping("/go/t/{topicId}")
    public CompletableFuture<ResponseEntity<String>> topic(@PathVariable String topicId) {
        return render(topicId,
                "t",
                id -> readSharePage.topic(new TopicIdentifier(id)),
                PUBLIC_FIVE_MINUTES);
    }

    /** Le statut d'un salon change : jamais mis en cache (un lien expiré doit le dire tout de suite). */
    @GetMapping("/go/j/{roomId}")
    public CompletableFuture<ResponseEntity<String>> room(@PathVariable String roomId) {
        return render(roomId,
                "j",
                id -> readSharePage.room(new RoomIdentifier(id)),
                CacheControl.noCache());
    }

    @GetMapping(value = "/.well-known/apple-app-site-association", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AppleAppSiteAssociation> appleAppSiteAssociation() {
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .body(AppleAppSiteAssociation.of(properties.appleAppIds()));
    }

    @GetMapping(value = "/.well-known/assetlinks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<AssetLink>> assetLinks() {
        AssetLink link = AssetLink.handleAllUrls(properties.androidPackage(), properties.androidSha256());
        return ResponseEntity.ok()
                .cacheControl(ONE_HOUR)
                .body(List.of(link));
    }

    private CompletableFuture<ResponseEntity<String>> render(String id,
                                                            String prefix,
                                                            Function<String, CompletableFuture<SharePage>> resolve,
                                                            CacheControl cacheControl) {
        if (!ID.matcher(id).matches()) {
            return CompletableFuture.completedFuture(ResponseEntity.notFound().build());
        }
        String linkPath = "/" + prefix + "/" + id;
        return resolve.apply(id).thenApply(page -> ResponseEntity.ok()
                .contentType(HTML)
                .cacheControl(cacheControl)
                .body(renderer.render(page, linkPath)));
    }
}
