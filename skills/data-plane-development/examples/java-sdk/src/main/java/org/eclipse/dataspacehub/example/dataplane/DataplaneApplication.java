/*
 *  Copyright (c) 2026 Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initial API and implementation
 *
 */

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
import org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes;
import org.eclipse.dataspacehub.example.dataplane.logic.FlowStateLookup;
import org.eclipse.dataspacehub.example.dataplane.logic.OnCompletedAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnPrepareAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnStartAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnStartedAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnTerminateAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OutcomeReporter;
import org.eclipse.dataspacehub.example.dataplane.api.TransferController;
import org.eclipse.dataspacehub.example.dataplane.server.JettyManager;

import java.net.URI;

import static java.lang.String.format;

public class DataplaneApplication {

    private static final String ID_KEY = "dataplane.id";
    private static final String API_PORT_KEY = "dataplane.api.port";
    private static final String API_PATH_KEY = "dataplane.api.path";

    //so <host>:<port>/<path> can be overridden for e.g. ingress scenarios
    private static final String URL_KEY = "dataplane.url";

    // Advertised base URL of the stand-in transfer endpoints; served by the same server, defaults to dataplane.url
    private static final String TRANSFER_URL_KEY = "dataplane.transfer.url";

    private static final String CONTROLPLANE_URL_KEY = "dataplane.controlplane.url";

    private static final int DEFAULT_PORT = 8888;
    private static final String DEFAULT_PATH = "/api";

    private static Dataplane dataplane;

    public static void main(String[] args) {
        var configProvider = new ConfigProvider();
        var oauth = OAuthConfiguration.from(configProvider);
        var tls = TlsConfiguration.from(configProvider).orElse(null);

        var id = configProvider.getOrDefault(ID_KEY, "workshop-test-dataplane");
        var port = configProvider.getOrDefault(API_PORT_KEY, String.valueOf(DEFAULT_PORT));
        var path = configProvider.getOrDefault(API_PATH_KEY, DEFAULT_PATH);
        var scheme = tls != null ? "https" : "http";
        var url = configProvider.getOrDefault(URL_KEY, scheme + "://localhost:" + port + path)
                .replaceAll("/+$", "");
        if (!"https".equalsIgnoreCase(URI.create(url).getScheme())) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Signaling URL does not use HTTPS as required by DPS RC4; HTTP is development-only");
        }
        var transferUrl = configProvider.getOrDefault(TRANSFER_URL_KEY, url).replaceAll("/+$", "");
        // Plain HTTP is used for local development; the HTTP Transfer Profile requires HTTPS transfer endpoints.
        if (!"https".equalsIgnoreCase(URI.create(transferUrl).getScheme())) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Transfer URL does not use HTTPS as required by the HTTP Transfer Profile; HTTP is development-only");
        }
        var requireHttps = HttpsRequirement.from(configProvider, transferUrl);
        if (!requireHttps) {
            System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Received data addresses are not required to use HTTPS; set "
                            + HttpsRequirement.TRANSFER_REQUIRE_HTTPS_KEY + "=true outside local development");
        }

        var backend = new BackendService(transferUrl);
        var jettyManager = new JettyManager();
        try {
            jettyManager.onFailure(failure -> {
                System.getLogger(DataplaneApplication.class.getName()).log(System.Logger.Level.ERROR,
                        "Data plane HTTP server failed", failure);
                backend.close();
            });
            var states = FlowStateLookup.of(() -> dataplane);
            var builder = Dataplane.newInstance()
                    .id(id)
                    .endpoint(URI.create(format("%s/v1/dataflows", url)))
                    // Incoming tokens must name this data plane as audience (aud identifies the receiving plane).
                    .registerAuthorization(new Oauth2ClientCredentialsAuthorization(oauth.jwksUri(), oauth.issuer(), id))
                    .authorizationProfile(oauth.authorizationProfile())
                    .onPrepare(new OnPrepareAction(backend, states))
                    .onStart(new OnStartAction(backend, states, requireHttps))
                    .onStarted(new OnStartedAction(backend, requireHttps))
                    .onCompleted(new OnCompletedAction())
                    .onTerminate(new OnTerminateAction(backend, states));
            EndpointTypes.PROFILES.forEach(builder::profile);
            dataplane = builder.build();
            var outcomes = new OutcomeReporter(dataplane);
            backend.onCompleted(outcomes::completed);
            backend.onErrored(outcomes::errored);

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

    private static void doControlPlaneRegistration(ConfigProvider configProvider) {
        var controlPlaneUrl = configProvider.get(CONTROLPLANE_URL_KEY);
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
