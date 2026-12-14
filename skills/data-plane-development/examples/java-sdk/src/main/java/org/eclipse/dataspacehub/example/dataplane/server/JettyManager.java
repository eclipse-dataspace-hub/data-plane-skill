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

package org.eclipse.dataspacehub.example.dataplane.server;

import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataspacehub.example.dataplane.config.TlsConfiguration;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.ee10.servlet.Source;
import org.eclipse.jetty.server.Connector;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.SecureRequestCustomizer;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.component.LifeCycle;
import org.eclipse.jetty.util.ssl.SslContextFactory;
import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.servlet.ServletContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class JettyManager {

    public JettyManager() {
        this.server = new Server();
    }

    private final List<Object> controllers = new ArrayList<>();
    private final Server server;
    private String path;

    public void configureServer(int port, String path) {
        configureServer(port, path, null);
    }

    /**
     * Configures a single connector: HTTPS with the given keystore, or plain HTTP if {@code tls} is {@code null}.
     */
    public void configureServer(int port, String path, TlsConfiguration tls) {
        this.path = path;

        ServerConnector connector;
        if (tls == null) {
            connector = new ServerConnector(server);
        } else {
            var sslContextFactory = new SslContextFactory.Server();
            sslContextFactory.setKeyStorePath(tls.keystorePath().toString());
            sslContextFactory.setKeyStorePassword(tls.keystorePassword());
            sslContextFactory.setKeyStoreType(tls.keystoreType());
            var httpConfig = new HttpConfiguration();
            httpConfig.addCustomizer(new SecureRequestCustomizer());
            connector = new ServerConnector(server, sslContextFactory, new HttpConnectionFactory(httpConfig));
        }
        connector.setPort(port);
        server.setConnectors(new Connector[]{connector});
    }

    public void registerController(Object controller) {
        controllers.add(controller);
    }

    public void onFailure(Consumer<Throwable> handler) {
        server.addEventListener(new LifeCycle.Listener() {
            @Override
            public void lifeCycleFailure(LifeCycle event, Throwable cause) {
                handler.accept(cause);
            }
        });
    }

    public Result<Void> startServer() {
        var servletHolder = configureServlet();
        var handler = new ServletContextHandler("/", ServletContextHandler.NO_SESSIONS);
        handler.getServletHandler().addServletWithMapping(servletHolder, path + "/*");
        server.setHandler(handler);

        try {
            server.start();
            return Result.success();
        } catch (Exception e) {
            return Result.failure(e);
        }
    }

    public int getLocalPort() {
        return ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    }

    public Result<Void> stopServer() {
        return Result.attempt(() -> {
            server.stop();
            return null;
        });
    }

    private ServletHolder configureServlet() {
        var resourceConfig = new ResourceConfig();
        resourceConfig.registerClasses(controllers.stream().map(Object::getClass).collect(Collectors.toSet()));
        resourceConfig.registerInstances(new Binder(controllers));
        resourceConfig.registerInstances(new ObjectMapperProvider());

        var servletContainer = new ServletContainer(resourceConfig);
        var servletHolder = new ServletHolder(Source.EMBEDDED);
        servletHolder.setServlet(servletContainer);
        return servletHolder;
    }

    private static class Binder extends AbstractBinder {
        private final List<Object> controllers;

        Binder(List<Object> controllers) {
            this.controllers = controllers;
        }

        @Override
        protected void configure() {
            controllers.forEach(c -> bind(c).to((Class<? super Object>) c.getClass()));
        }
    }
}
