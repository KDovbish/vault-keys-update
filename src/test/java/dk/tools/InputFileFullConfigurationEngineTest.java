package dk.tools;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.util.BufferedReaderFileWithComments;
import dk.util.HelpService;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class InputFileFullConfigurationEngineTest{

    @Test
    void oneLineConfigurationParse() throws JsonProcessingException {

        InputFileFullConfigurationEngine inputFileEngine = new InputFileFullConfigurationEngine(new HelpService(), new ObjectMapper());

        inputFileEngine.line = "set webfront/arrestsmodule/configuration/user = \"admin\"";
        inputFileEngine.oneLineConfigurationParse();
        System.out.println(inputFileEngine.vaultKeyForUpdateStorage);
        assertEquals(1, inputFileEngine.vaultKeyForUpdateStorage.size());
        assertTrue(inputFileEngine.vaultKeyForUpdateStorage.containsKey("webfront"));
        assertTrue(inputFileEngine.vaultKeyForUpdateStorage.get("webfront").containsKey("arrestsmodule/configuration"));
        assertTrue(inputFileEngine.vaultKeyForUpdateStorage.get("webfront").get("arrestsmodule/configuration").containsKey("user"));
        assertEquals("admin", inputFileEngine.vaultKeyForUpdateStorage.get("webfront").get("arrestsmodule/configuration").get("user"));


        inputFileEngine.line = " Set webfront/arrestsmodule/configuration/user2 = \"admin2\"";
        inputFileEngine.oneLineConfigurationParse();
        System.out.println(inputFileEngine.vaultKeyForUpdateStorage);
        assertEquals(1, inputFileEngine.vaultKeyForUpdateStorage.size());
        assertTrue(inputFileEngine.vaultKeyForUpdateStorage.containsKey("webfront"));
        assertTrue(inputFileEngine.vaultKeyForUpdateStorage.get("webfront").containsKey("arrestsmodule/configuration"));
        assertTrue(inputFileEngine.vaultKeyForUpdateStorage.get("webfront").get("arrestsmodule/configuration").containsKey("user"));
        assertTrue(inputFileEngine.vaultKeyForUpdateStorage.get("webfront").get("arrestsmodule/configuration").containsKey("user2"));
        assertEquals("admin", inputFileEngine.vaultKeyForUpdateStorage.get("webfront").get("arrestsmodule/configuration").get("user"));
        assertEquals("admin2", inputFileEngine.vaultKeyForUpdateStorage.get("webfront").get("arrestsmodule/configuration").get("user2"));


        inputFileEngine.line = " Set cfront/iDigitalSalary/configuration/DebugLevel = 3";
        inputFileEngine.oneLineConfigurationParse();
        System.out.println(inputFileEngine.vaultKeyForUpdateStorage);
        assertEquals(2, inputFileEngine.vaultKeyForUpdateStorage.size());
        assertEquals(3, inputFileEngine.vaultKeyForUpdateStorage.get("cfront").get("iDigitalSalary/configuration").get("DebugLevel"));
        assertEquals(Integer.class, inputFileEngine.vaultKeyForUpdateStorage.get("cfront").get("iDigitalSalary/configuration").get("DebugLevel").getClass());

    }


    @Test
    void splitTest() {

        String line;
        String ONE_LINE_CONFIGURATION_LABEL = "^\\s*(?i:set)\\s+";

        line = " SET   setwebfront/arrestsmodule/configuration/user = \"admin\"";
        String[] linePart = line.split(ONE_LINE_CONFIGURATION_LABEL);
        for (int i = 0; i <= linePart.length - 1; i++ ) {
            System.out.println(i + ": " + "\"" + linePart[i] + "\"");
        }

    }


    //  Проверка правильности конструирования регулярных выражений для конфигураций
    @Test
    void regexTest() {
        char KEYVALUE_SEPERATOR = '=';
        char PATH_SEPERATOR = '/';
        String ONE_LINE_CONFIGURATION_LABEL = "^\\s*(?i:set)\\s+";
        String SECRET_DESCRIPTION_CONFIGURATION_LABEL = "^\\s*(?i:secret)\\s+";

        String ONE_LINE_CONFIGURATION_REGEX =
                ONE_LINE_CONFIGURATION_LABEL +
                        "[a-zA-Z0-9_-]+" +
                        String.valueOf(PATH_SEPERATOR) +
                        "([a-zA-Z0-9_-]+" + String.valueOf(PATH_SEPERATOR) + ")+[a-zA-Z0-9_-]+\\s*" + String.valueOf(KEYVALUE_SEPERATOR) + "\\s*.+\\s*";

        assertEquals("^\\s*(?i:set)\\s+[a-zA-Z0-9_-]+/([a-zA-Z0-9_-]+/)+[a-zA-Z0-9_-]+\\s*=\\s*.+\\s*", ONE_LINE_CONFIGURATION_REGEX);


        String SECRET_DESCRIPTION_CONFIGURATION_REGEX =
                SECRET_DESCRIPTION_CONFIGURATION_LABEL +
                        "[a-zA-Z0-9_-]+" + String.valueOf(PATH_SEPERATOR) +
                        "([a-zA-Z0-9_-]+" + String.valueOf(PATH_SEPERATOR) + ")*[a-zA-Z0-9_-]+\\s*";

        assertEquals("^\\s*(?i:secret)\\s+[a-zA-Z0-9_-]+/([a-zA-Z0-9_-]+/)*[a-zA-Z0-9_-]+\\s*", SECRET_DESCRIPTION_CONFIGURATION_REGEX);
    }


    String ConfigFileContentGenerator() {
        return String.join("\n", "secret webfront/arrestsmodule/google/configuration",
                "#  comment 1",
                "{",
                "\"username\": \"Ivan Ivanov\",",
                "",
                "",
                "\"number\": 10,",
                "\"array\": [\"str1\", \"str2\", \"str3\"],",
                "#  comment 2",
                "\"object\": {\"str\": \"strvalue\", \"number2\": 500}",
                "}");
    }


    @Test
    void secretConfigurationParse() throws IOException {

        System.out.println(ConfigFileContentGenerator());

        InputFileFullConfigurationEngine inputFileEngine = new InputFileFullConfigurationEngine(new HelpService(), new ObjectMapper());

        inputFileEngine.file = new BufferedReaderFileWithComments( new StringReader( ConfigFileContentGenerator() ));
        //  Вычитываем первую строку с описанием секрета, т.е. имитация события, которая приводит к вызову метода secretConfigurationParse()
        inputFileEngine.line = inputFileEngine.file.readLine();
        //  Вызов метода, который проверяем
        inputFileEngine.secretConfigurationParse();

        System.out.println(inputFileEngine.vaultKeyForUpdateStorage);

        assertEquals(1, inputFileEngine.vaultKeyForUpdateStorage.size());

    }


    String ConfigFileContentGenerator2() {
        return String.join("\n",
                "# comment",
                "set webfront/arrestsmodule/google/configuration/string = \"StringValue\"",
                "",
                "#  comment",
                "secret webfront/nais/google/configuration",
                "{",
                "\"String\": \"StringValue\",",
                "\"Number\": 4,",
                "\"Array\": [\"s1\", \"s2\", \"s3\"]",
                "}",
                "set webfront/nais/google/configuration/number = 500",
                "set cfront/host/diia/credentials/string = \"stringValue\"");
    }


    @Test
    void read_and_parse() throws IOException {

        System.out.println(ConfigFileContentGenerator2());

        InputFileFullConfigurationEngine inputFileEngine = new InputFileFullConfigurationEngine(new HelpService(), new ObjectMapper());
        Map<String, Map<String, Map<String, Object>>> storage = inputFileEngine.read_and_parse( new StringReader(ConfigFileContentGenerator2()) );

        assertEquals(2, storage.size());

        System.out.println(storage);

    }
}