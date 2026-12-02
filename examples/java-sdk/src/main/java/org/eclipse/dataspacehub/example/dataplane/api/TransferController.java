package org.eclipse.dataspacehub.example.dataplane.api;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Response;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Stand-in HTTP transfer endpoints as defined in {@code docs/stand-in-backend.md}. Replace with the actual transfer
 * technology when building a real data plane.
 */
@Path("/transfer")
public class TransferController {
    @GET
    @Path("/pull")
    @Produces(BackendService.CONTENT_TYPE)
    public String pull() {
        return BackendService.PAYLOAD;
    }

    @POST
    @Path("/push")
    @Consumes("*/*")
    public Response push(InputStream body) throws IOException {
        body.transferTo(OutputStream.nullOutputStream());
        return Response.ok().build();
    }
}
