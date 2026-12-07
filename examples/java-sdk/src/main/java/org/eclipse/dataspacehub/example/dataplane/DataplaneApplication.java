package org.eclipse.dataspacehub.example.dataplane;

import org.eclipse.dataplane.Dataplane;
import org.eclipse.dataplane.domain.registration.Oauth2ClientCredentialsAuthorization;
import org.eclipse.dataplane.port.DataPlaneRegistrationApiController;
import org.eclipse.dataplane.port.DataPlaneSignalingApiController;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.eclipse.dataspacehub.example.dataplane.config.ConfigProvider;
import org.eclipse.dataspacehub.example.dataplane.config.HttpsRequirement;
import org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration;
import org.eclipse.dataspacehub.example.dataplane.config.TlsConfiguration;
import org.eclipse.dataspacehub.example.dataplane.logic.OnCompletedAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnPrepareAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnStartAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnStartedAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnTerminateAction;
import org.eclipse.dataspacehub.example.dataplane.api.TransferController;
import org.eclipse.dataspacehub.example.dataplane.server.JettyManager;

import java.net.URI;

import static java.lang.String.format;

public class DataplaneApplication {

    private static final String CONFIG_KEY_ID = "dataplane.id";
    private static final String CONFIG_KEY_PORT = "dataplane.api.port";
    private static final String CONFIG_KEY_PATH = "dataplane.api.path";

    //so <host>:<port>/<path> can be overridden for e.g. ingress scenarios
    private static final String CONFIG_KEY_URL = "dataplane.url";

    // Advertised base URL of the stand-in transfer endpoints; served by the same server, defaults to dataplane.url
    private static final String CONFIG_KEY_TRANSFER_URL = "dataplane.transfer.url";

    private static final String CONFIG_KEY_CP_URL = "dataplane.controlplane.url";

    private static final int DEFAULT_PORT = 8888;
    private static final String DEFAULT_PATH = "/api";

    private static Dataplane dataplane;

    public static void main(String[] args) {
        var configProvider = new ConfigProvider();
        var oauth = OAuthConfiguration.from(configProvider);
        var tls = TlsConfiguration.from(configProvider).orElse(null);

        var id = configProvider.getOrDefault(CONFIG_KEY_ID, "workshop-test-dataplane");
        var port = configProvider.getOrDefault(CONFIG_KEY_PORT, String.valueOf(DEFAULT_PORT));
        var path = configProvider.getOrDefault(CONFIG_KEY_PATH, DEFAULT_PATH);
        var scheme = tls != null ? "https" : "http";
        var url = configProvider.getOrDefault(CONFIG_KEY_URL, scheme + "://localhost:" + port + path)
                .replaceAll("/+$", "");
        if (!"https".equalsIgnoreCase(URI.create(url).getScheme())) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Signaling URL does not use HTTPS as required by DPS RC4; HTTP is development-only");
        }
        var transferUrl = configProvider.getOrDefault(CONFIG_KEY_TRANSFER_URL, url).replaceAll("/+$", "");
        // Plain HTTP is used for local development; the HTTP Transfer Profile requires HTTPS transfer endpoints.
        if (!"https".equalsIgnoreCase(URI.create(transferUrl).getScheme())) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Transfer URL does not use HTTPS as required by the HTTP Transfer Profile; HTTP is development-only");
        }
        var requireHttps = HttpsRequirement.from(configProvider, transferUrl);
        if (!requireHttps) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Received data addresses are not required to use HTTPS; set "
                            + HttpsRequirement.REQUIRE_HTTPS + "=true outside local development");
        }

        var backend = new BackendService(transferUrl);
        var jettyManager = new JettyManager();
        try {
            jettyManager.onFailure(failure -> {
                System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.ERROR,
                        "Data plane HTTP server failed", failure);
                backend.close();
            });
            dataplane = Dataplane.newInstance()
                    .id(id)
                    .endpoint(URI.create(format("%s/v1/dataflows", url)))
                    .registerAuthorization(new Oauth2ClientCredentialsAuthorization(oauth.jwksUri()))
                    .authorizationProfile(oauth.authorizationProfile())
                    .profile("https://w3id.org/dspace-sig/profile/http-push")
                    .profile("https://w3id.org/dspace-sig/profile/http-pull")
                    .onPrepare(new OnPrepareAction(backend))
                    .onStart(new OnStartAction(backend, requireHttps))
                    .onStarted(new OnStartedAction(backend, requireHttps))
                    .onCompleted(new OnCompletedAction())
                    .onTerminate(new OnTerminateAction())
                    .build();
            backend.onCompleted(DataplaneApplication::notifyCompleted);
            backend.onErrored(DataplaneApplication::notifyErrored);

            jettyManager.configureServer(Integer.parseInt(port), path, tls);
            jettyManager.registerController(new DataPlaneSignalingApiController(dataplane));
            jettyManager.registerController(new DataPlaneRegistrationApiController(dataplane));
            jettyManager.registerController(new TransferController());

            var serverResult = jettyManager.startServer();
            if (serverResult.failed()) {
                throw new IllegalStateException("Data plane HTTP server failed to start", serverResult.getException());
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    backend.close();
                } finally {
                    jettyManager.stopServer();
                }
            }, "dataplane-shutdown"));

            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.INFO, "Data plane started. Listening on port {0}.", String.valueOf(port));
            doControlPlaneRegistration(configProvider);
        } catch (RuntimeException | Error failure) {
            try {
                backend.close();
            } finally {
                jettyManager.stopServer();
            }
            throw failure;
        }
    }

    private static void notifyCompleted(String id) {
        try {
            var result = dataplane.notifyCompleted(id);
            if (result.failed()) {
                var failure = result.getException();
                System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.ERROR,
                        "Completion callback failed for " + id, failure);
                if (!restoreInterrupt(failure)) {
                    notifyErrored(id, failure);
                }
            }
        } catch (RuntimeException failure) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.ERROR,
                    "Completion callback threw for " + id, failure);
            if (!restoreInterrupt(failure)) {
                notifyErrored(id, failure);
            }
        }
    }

    private static void notifyErrored(String id, Throwable failure) {
        try {
            var result = dataplane.notifyErrored(id, failure);
            if (result.failed()) {
                restoreInterrupt(result.getException());
                System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.ERROR,
                        "Error callback failed for " + id, result.getException());
            }
        } catch (RuntimeException reportingError) {
            restoreInterrupt(reportingError);
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.ERROR,
                    "Error callback threw for " + id, reportingError);
        }
    }

    private static boolean restoreInterrupt(Throwable failure) {
        // SDK Results may capture InterruptedException without restoring the thread flag.
        for (var cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof InterruptedException) {
                Thread.currentThread().interrupt();
                return true;
            }
        }
        return Thread.currentThread().isInterrupted();
    }

    private static void doControlPlaneRegistration(ConfigProvider configProvider) {
        var controlPlaneUrl = configProvider.get(CONFIG_KEY_CP_URL);
        if (controlPlaneUrl == null) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.INFO, "No control plane URL specified, will not perform registration. You may still manually register this data plane instance with a control plane.");
            return;
        }

        var result = dataplane.registerOn(controlPlaneUrl);
        if (result.failed()) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.WARNING, "Control plane registration at " + controlPlaneUrl + " failed", result.getException());
            return;
        }

        System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.INFO, "Registered at control plane at {0}.", controlPlaneUrl);
    }

}
