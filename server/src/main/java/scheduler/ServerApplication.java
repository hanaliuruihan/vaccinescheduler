package scheduler;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import scheduler.db.ConnectionManager;
import scheduler.service.SchedulerService;

@SpringBootApplication
public class ServerApplication {
    @Bean
    SchedulerService schedulerService(@Value("${scheduler.db:}") String file) throws SQLException, IOException {
        Path root = Path.of("server").toFile().isDirectory() ? Path.of(".") : Path.of("..");
        Path database = file.isBlank() ? root.resolve("vaccinescheduler.db") : Path.of(file);
        return new SchedulerService(new ConnectionManager(database));
    }

    public static void main(String[] args) {
        SpringApplication.run(ServerApplication.class, args);
    }
}
