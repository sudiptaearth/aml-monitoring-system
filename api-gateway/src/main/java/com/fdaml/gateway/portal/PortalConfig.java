package com.fdaml.gateway.portal;

import java.time.Duration;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.server.reactive.HttpHandler;
import org.springframework.http.server.reactive.ReactorHttpHandlerAdapter;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

/**
 * Serves the built React portal from {@code fdaml.portal.directory}, for running without Docker. Off by default:
 * elsewhere nginx does this, and the rules here match frontend-react/nginx.conf.
 */
@Configuration
@ConditionalOnProperty("fdaml.portal.directory")
public class PortalConfig {

    private static final String CONTENT_SECURITY_POLICY = "default-src 'self'; img-src 'self' data: blob:; "
            + "frame-src 'self' blob:; style-src 'self' 'unsafe-inline'; object-src 'none'; base-uri 'self'; "
            + "frame-ancestors 'none'";

    @Bean
    RouterFunction<ServerResponse> portal(@Value("${fdaml.portal.directory}") String directory) {
        Resource root = new FileSystemResource(directory + "/");
        Resource index = new FileSystemResource(directory + "/index.html");
        Function<ServerRequest, Mono<Resource>> files = RouterFunctions.resourceLookupFunction("/**", root);
        return RouterFunctions.resources(request -> {
            String path = request.path();
            if (path.startsWith("/api/") || path.startsWith("/actuator/")) {
                return Mono.empty();
            }
            // Any other address is a page inside the portal, which index.html opens.
            return files.apply(request).switchIfEmpty(path.startsWith("/assets/") ? Mono.empty() : Mono.just(index));
        }, (file, headers) -> {
            headers.set("Content-Security-Policy", CONTENT_SECURITY_POLICY);
            // Vite puts a content hash in the names of the files in /assets, so those never change.
            boolean hashed = file.getFilename() != null && file.getFilename().matches(".+-[\\w-]{8}\\.\\w+");
            headers.setCacheControl(hashed ? CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()
                    : CacheControl.noStore());
        });
    }

    /** A second port with the same content as the gateway's own, so the portal has its usual address. */
    @Bean(destroyMethod = "disposeNow")
    @ConditionalOnProperty("fdaml.portal.port")
    DisposableServer portalServer(HttpHandler handler, @Value("${server.address:127.0.0.1}") String address,
                                  @Value("${fdaml.portal.port}") int port) {
        return HttpServer.create().host(address).port(port).handle(new ReactorHttpHandlerAdapter(handler)).bindNow();
    }
}
