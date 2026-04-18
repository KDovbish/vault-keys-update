package dk.tools;

import lombok.RequiredArgsConstructor;
import org.apache.commons.cli.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.vault.authentication.TokenAuthentication;
import org.springframework.vault.client.VaultEndpoint;
import org.springframework.vault.core.VaultTemplate;

import java.io.IOException;
import java.net.URI;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class MainThread implements CommandLineRunner {

    static final Logger logger = LoggerFactory.getLogger(MainThread.class);

    private final InputFileEngine inputFileEngine;
    private final Options options;
    private final VaultUpdateEngine vaultUpdateEngine;
    private final Configuration configuration;

    private CommandLine commandLine;
    private VaultEndpoint vaultEndpoint;
    private Map<String, Map<String, Map<String, Object>>> vaultKeyForUpdateStorage;
    private VaultTemplate vaultTemplate;


    @Override
    public void run(String... args) throws IOException {

        logger.debug("BEGIN");

        options.addOption(Option.builder("a").longOpt("address").hasArg(true).required(true).desc("vault address").argName("http|https://host[:port]").build())
                .addOption(Option.builder("t").longOpt("token").hasArg(true).required(true).desc("secret vault token").argName("token").build())
                .addOption(Option.builder("i").longOpt("inputfile").hasArg(true).required(true).desc("file with key/value for update").argName("file").build())
                .addOption(Option.builder().longOpt("create-not-exist").hasArg(false).required(false).desc("create not exist key").build())
                .addOption(Option.builder().longOpt("test-mode").hasArg(false).required(false).desc("without save in vault").build());

        //  Стандартная первичная обработка параметров командной строки, которые задал пользователь
        try {
            commandLine = new DefaultParser().parse(options, args);
        } catch (ParseException pe) {
            new HelpFormatter().printHelp("java -jar vault-keys-update.jar", "Parameters:", options, "", true);
            return;
        }

        //  Проверяем, требует ли пользователь, чтобы несуществующие ключи, которые он задал в своей конфигурации обновления, создавались.
        if (commandLine.hasOption("create-not-exist")) configuration.CREATE_NOT_EXIST_KEY = true;
        //  Проверяем, требует ли пользователь включения тестового режима(прогона)
        if (commandLine.hasOption("test-mode")) configuration.TESTMODE = true;

        //  Вычитываем в хранилище-карту все движки/секреты/ключи_значения которые пользователь задал как
        //  требующие обновления
        vaultKeyForUpdateStorage = inputFileEngine.read_and_parse(commandLine.getOptionValue("inputfile"));
        logger.debug(vaultKeyForUpdateStorage.toString());

        //  В случае, если пользователь ничего не задал или задал бред, который не получилось распарсить,
        //  то на выход...
        if (vaultKeyForUpdateStorage.size() == 0) return;

        //  Определяем параметры поключения к волту
        vaultEndpoint = VaultEndpoint.from(URI.create(commandLine.getOptionValue("address")));
        logger.debug(vaultEndpoint.toString());

        //  Инициализируем взаимодействие с волтом.
        vaultTemplate = new VaultTemplate(vaultEndpoint, new TokenAuthentication( commandLine.getOptionValue("token") ));
        logger.debug(vaultTemplate.toString());

        //  Запускаем обновление уже открытого волта
        vaultUpdateEngine.run(vaultTemplate, vaultKeyForUpdateStorage);

        logger.debug("END");

    }
}
