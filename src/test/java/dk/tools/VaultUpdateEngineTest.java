package dk.tools;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.util.HelpService;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.vault.authentication.TokenAuthentication;
import org.springframework.vault.client.VaultEndpoint;
import org.springframework.vault.core.VaultTemplate;
import org.springframework.vault.core.VaultVersionedKeyValueOperations;

import java.io.IOException;
import java.io.StringReader;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class VaultUpdateEngineTest {

    //
    String ConfigFileGenerator() {
        return String.join(
                "\n",
                "#  Комментарий",
                "secret/arrestsmodule/configuration/String = \"This is password\"",  /* "String": "This is password" */
                "", /* пустая строка*/
                "secret/arrestsmodule/configuration/string = \"This is password 2\"",  /* "string": "This is password 2" */
                "secret/arrestsmodule/configuration/Number = 200",
                "secret/arrestsmodule/configuration/FloatNumber = \"Строка вместо флоат-значения\"",
                "secret/arrestsmodule/configuration/NumberArray = [10, 20, 30, 40, 50]",
                "secret/arrestsmodule/credentials/Object = {\"numberKey\": 40, \"stringKey\": \"Hello Word!\"}",

                "webfront/arrestsmodule/configuration/StringArray = [\"Первый\", \"Второй\"]",
                "webfront/arrestsmodule/configuration/Number = 4000"
        );
    }


    @Disabled
    @Test
    void run() throws IOException {

        //System.out.println(ConfigFileGenerator());

        String vaultHost = "192.168.0.110";

        //  Заполняем волт стандартными исходными значениями
        fillVault(vaultHost, "secret");
        fillVault(vaultHost, "webfront");

        //  Читаем в карту конфигурацию заданную пользователем
        Map<String, Map<String, Map<String, Object>>> mapForUpdate = new InputFileOneLineConfigurationEngine(new HelpService(), new ObjectMapper())
                .read_and_parse( new StringReader(ConfigFileGenerator()) );

        //  Выводим на консоль карту конфигурации, заданную пользователем
        System.out.println(mapForUpdate);

        //  Инициализация работы с волтом
        VaultEndpoint vaultEndpoint = new VaultEndpoint();
        vaultEndpoint.setHost(vaultHost);
        vaultEndpoint.setPort(8200);
        vaultEndpoint.setScheme("http");
        VaultTemplate vaultTemplate = new VaultTemplate(vaultEndpoint, new TokenAuthentication("vault"));

        //  Ссылка на карту куда будет вычитываться волт
        Map<String, Object> secret;
        //  Ссылка на объект, который инкапсулирует операции с конкретным движком
        VaultVersionedKeyValueOperations vaultOperations;

        //  Вычитываем и проверяем текущее состояние волта
        vaultOperations = vaultTemplate.opsForVersionedKeyValue("secret");
        //  Вычитываем и проверяем первый секрет на движке
        secret = vaultOperations.get("arrestsmodule/configuration").getData();
        assertEquals(20.25d, secret.get("FloatNumber"));
        assertEquals(10, secret.get("Number"));
        assertEquals(ArrayList.class, secret.get("NumberArray").getClass());
        assertEquals(Integer.class, ((ArrayList) secret.get("NumberArray")).get(0).getClass());
        assertEquals(2, ((ArrayList) secret.get("NumberArray")).get(1));
        assertEquals(LinkedHashMap.class, secret.get("Object").getClass());
        assertEquals(Integer.class, ((LinkedHashMap) secret.get("Object")).get("numberKey").getClass());
        assertEquals(String.class, ((LinkedHashMap) secret.get("Object")).get("stringKey").getClass());
        assertEquals(ArrayList.class, secret.get("StringArray").getClass());
        assertEquals(String.class, ((ArrayList) secret.get("StringArray")).get(1).getClass());
        //  Вычитываем и проверяем второй секрет в движке
        secret = vaultOperations.get("arrestsmodule/credentials").getData();
        assertEquals(20.25d, secret.get("FloatNumber"));
        assertEquals(10, secret.get("Number"));
        assertEquals(ArrayList.class, secret.get("NumberArray").getClass());
        assertEquals(Integer.class, ((ArrayList) secret.get("NumberArray")).get(0).getClass());
        assertEquals(2, ((ArrayList) secret.get("NumberArray")).get(1));
        assertEquals(LinkedHashMap.class, secret.get("Object").getClass());
        assertEquals(Integer.class, ((LinkedHashMap) secret.get("Object")).get("numberKey").getClass());
        assertEquals(String.class, ((LinkedHashMap) secret.get("Object")).get("stringKey").getClass());
        assertEquals(ArrayList.class, secret.get("StringArray").getClass());
        assertEquals(String.class, ((ArrayList) secret.get("StringArray")).get(1).getClass());

        //  Обновляем волт согласно карте в которой прописана конфигурация пользователя
        new VaultUpdateEngine(new Configuration()).run(vaultTemplate, mapForUpdate);

        //  Вычитываем и проверяем обновленное состояние волта
        //  Проверяем первый секрет
        secret = vaultOperations.get("arrestsmodule/configuration").getData();
        assertEquals("This is password", secret.get("String"));
        assertEquals(200, secret.get("Number"));
        assertEquals(String.class, secret.get("FloatNumber").getClass());
        assertEquals("Строка вместо флоат-значения", secret.get("FloatNumber"));
        assertEquals(Integer.class, ((ArrayList) secret.get("NumberArray")).get(0).getClass());
        assertEquals(50, ((ArrayList) secret.get("NumberArray")).get(4));
        //  Проверяем второй секрет
        secret = vaultOperations.get("arrestsmodule/credentials").getData();
        assertEquals(LinkedHashMap.class, secret.get("Object").getClass());
        assertEquals(Integer.class, ((LinkedHashMap) secret.get("Object")).get("numberKey").getClass());
        assertEquals(40, ((LinkedHashMap) secret.get("Object")).get("numberKey"));
        assertEquals(String.class, ((LinkedHashMap) secret.get("Object")).get("stringKey").getClass());

        //  Инициализируем работу с движком webfront
        vaultOperations = vaultTemplate.opsForVersionedKeyValue("webfront");
        secret = vaultOperations.get("arrestsmodule/configuration").getData();
        assertEquals(4000, secret.get("Number"));

    }


    @Disabled
    @Test
    void manual_fill_vault() throws JsonProcessingException {
        String vaultHost = "192.168.0.115";
        fillVault(vaultHost, "secret");
        fillVault(vaultHost, "webfront");
    }


    /**
     * Наполнить секрет в реальном волте
     * @param engineName Имя уже существующего движка
     * @throws JsonProcessingException Intermediate base class for all problems encountered when processing (parsing, generating) JSON content that are not pure I/O problems
     */
    void fillVault(String vaultHost, String engineName) throws JsonProcessingException {

        VaultEndpoint vaultEndpoint = new VaultEndpoint();

        vaultEndpoint.setHost(vaultHost);
        vaultEndpoint.setPort(8200);
        vaultEndpoint.setScheme("http");

        VaultTemplate vaultTemplate = new VaultTemplate(vaultEndpoint, new TokenAuthentication("vault"));

        VaultVersionedKeyValueOperations vaultOperations = vaultTemplate.opsForVersionedKeyValue(engineName);

        ObjectMapper objectMapper = new ObjectMapper();
        Map<String, Object> secretMap = objectMapper.readValue(getJSON(), Map.class);

        vaultOperations.put("arrestsmodule/configuration", secretMap);
        vaultOperations.put("arrestsmodule/credentials", secretMap);
    }



    //  JSON для запись в карту секрета
    String getJSON() {
        String json = String.join("\n",
                "{",
                "\"String\": \"https://google.com\",",
                "\"Number\": 10,",
                "\"FloatNumber\": 20.25,",
                "\"NumberArray\": [1, 2, 3],",
                "\"StringArray\": [\"aaa\", \"bbb\", \"ccc\"],",
                "\"Object\": {\"numberKey\": 4, \"stringKey\": \"Hello Word!\"}",
                "}"
        );
        return json;
    }


}