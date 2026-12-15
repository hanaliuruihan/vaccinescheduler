package scheduler;

import java.io.*;
import org.springframework.beans.factory.annotation.Autowired;
import scheduler.service.SchedulerService;
import java.net.*;
import java.net.http.*;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ServerApplicationTests {
    @TempDir static Path directory;
    @LocalServerPort int port;
    @Autowired SchedulerService service;

    private String terminal(String commands) throws IOException {
        var output = new ByteArrayOutputStream();
        Scheduler.run(service, new ByteArrayInputStream(commands.getBytes()), new PrintStream(output));
        return output.toString();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("scheduler.db", () -> directory.resolve("test.db").toString());
    }

    private HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    private String call(HttpClient client, String path, String json, int expected) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/" + path));
        if (json != null) request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), path + " " + response.body());
        return response.body();
    }

    @Test
    void booking() throws Exception {
        var doctor = browser();
        var patient = browser();
        String credentials = "{\"username\":\"alex\",\"role\":\"patient\",\"password\":\"Example1!\"}";
        String slot = "{\"date\":\"2030-01-01\",\"vaccine\":\"Flu\"}";
        String stock = "{\"name\":\"Flu\",\"doses\":2}";
        call(patient, "appointments", null, 401);
        call(doctor, "register", credentials.replace("alex","lee").replace("patient","caregiver"), 200);
        String account = call(patient, "register", credentials, 200);
        assertTrue(account.contains("\"role\":\"patient\""));
        call(patient, "vaccines", stock, 403);
        call(doctor, "availability", slot, 200);
        call(doctor, "availability", slot, 409);
        call(patient, "appointments", slot, 409);
        assertTrue(call(patient, "availability?date=2030-01-01", null, 200).contains("lee"));
        call(doctor, "vaccines", stock, 200);
        call(patient, "appointments", slot, 200);
        call(patient, "appointments", slot, 409);
        assertTrue(call(doctor, "appointments", null, 200).contains("alex"));
        assertTrue(call(patient, "vaccines", null, 200).contains("\"doses\":1"));
        call(patient, "logout", "{}", 200);
        call(patient, "appointments", null, 401);
        call(patient, "login", credentials.replace("Example","Incorrect"), 401);
        call(patient, "login", credentials, 200);
        assertTrue(call(patient, "appointments", null, 200).contains("lee"));

        // A web account sees its booking in the CLI and publishes a slot back to the web.
        String result = terminal("""
                login_caregiver lee Example1!
                show_appointments
                upload_availability 2030-01-02
                quit
                """);
        assertTrue(result.contains("1 Flu 2030-01-01 alex"), result);
        assertTrue(call(patient, "availability?date=2030-01-02", null, 200).contains("lee"));
    }
}
