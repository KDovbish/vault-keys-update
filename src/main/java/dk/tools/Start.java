package dk.tools;

import dk.util.HelpService;
import org.apache.commons.cli.Options;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class Start  {
    public static void main(String[] args) {
        SpringApplication.run(Start.class, args);
    }

    @Bean
    public HelpService getHelpServiceBean() { return new HelpService(); }

    @Bean
    public Options getCommandLineOptionsBean() {
        return new Options();
    }
}
