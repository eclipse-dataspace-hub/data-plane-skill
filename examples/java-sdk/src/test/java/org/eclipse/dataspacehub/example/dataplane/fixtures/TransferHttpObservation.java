package org.eclipse.dataspacehub.example.dataplane.fixtures;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.WriterInterceptor;
import jakarta.ws.rs.ext.WriterInterceptorContext;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Observes bytes consumed/emitted by the real TransferController, without replacing it. */
public final class TransferHttpObservation implements ContainerRequestFilter, WriterInterceptor {
    public final CountDownLatch requestReached = new CountDownLatch(1);
    public final BlockingQueue<byte[]> received = new LinkedBlockingQueue<>();
    private final CountDownLatch accepted;

    public TransferHttpObservation(CountDownLatch accepted) {
        this.accepted = accepted;
    }

    @Override
    public void filter(ContainerRequestContext request) throws IOException {
        if (!request.getUriInfo().getPath().equals("transfer/push")
                && !request.getUriInfo().getPath().equals("transfer/pull")) {
            return;
        }
        requestReached.countDown();
        await(accepted);
        if (request.getUriInfo().getPath().equals("transfer/pull")) {
            request.setProperty("test.observePullBytes", Boolean.TRUE);
        }
        if (request.getUriInfo().getPath().equals("transfer/push")) {
            var capture = new ByteArrayOutputStream();
            request.setEntityStream(new FilterInputStream(request.getEntityStream()) {
                private boolean reported;

                @Override
                public int read() throws IOException {
                    int value = in.read();
                    if (value < 0) {
                        report();
                    } else {
                        capture.write(value);
                    }
                    return value;
                }

                @Override
                public int read(byte[] bytes, int offset, int length) throws IOException {
                    int count = in.read(bytes, offset, length);
                    if (count < 0) {
                        report();
                    } else {
                        capture.write(bytes, offset, count);
                    }
                    return count;
                }

                private void report() {
                    if (!reported) {
                        reported = true;
                        received.add(capture.toByteArray());
                    }
                }
            });
        }
    }

    @Override
    public void aroundWriteTo(WriterInterceptorContext context) throws IOException {
        if (!Boolean.TRUE.equals(context.getProperty("test.observePullBytes"))) {
            context.proceed();
            return;
        }
        var original = context.getOutputStream();
        var capture = new ByteArrayOutputStream();
        context.setOutputStream(new FilterOutputStream(original) {
            @Override
            public void write(int value) throws IOException {
                out.write(value);
                capture.write(value);
            }

            @Override
            public void write(byte[] bytes, int offset, int length) throws IOException {
                out.write(bytes, offset, length);
                capture.write(bytes, offset, length);
            }
        });
        try {
            context.proceed();
            context.getOutputStream().flush();
            received.add(capture.toByteArray());
        } finally {
            context.setOutputStream(original);
        }
    }

    public static void await(CountDownLatch gate) throws IOException {
        try {
            if (!gate.await(10, TimeUnit.SECONDS)) {
                throw new IOException("Timed out waiting for SDK acceptance/persistence gate");
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IOException(failure);
        }
    }
}
