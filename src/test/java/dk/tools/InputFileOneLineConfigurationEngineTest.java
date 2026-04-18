package dk.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.util.HelpService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;

class InputFileOneLineConfigurationEngineTest {

    /*
    Генерирует содержимое конфигурационного файла, как строку.
    Используется для инициализации ридера символьного потока: new StringReader(...string...), чтобы
    провести тест метода read_and_parse()
     */
    String ConfigFileGenerator() {
        return String.join(
                "\n",
                "#  Комментарий",
                "webfront/arrestsmodule/google1/credentials/DBpassword = \"Password\"",  /* dbpassword = "password" */
                "", /* пустая строка*/
                "cfront/g1cfrntapp02/map/credentials/dbuserlimit = 4",
                "#  Комментарий",
                "cfront/g1cfrntapp02/map/configuration/timeouts = [1, 2, 3, 4]",
                "cfront/g1cfrntapp02/map/configuration/type = {\"color\": \"red\", \"height\": 154}"
        );
    }

    @Test
    void read_and_parse() throws IOException {

        InputFileOneLineConfigurationEngine inputFileOneLineConfigurationEngine = new InputFileOneLineConfigurationEngine(new HelpService(), new ObjectMapper());
        Map<String, Map<String, Map<String, Object>>> map = inputFileOneLineConfigurationEngine.read_and_parse(new StringReader(ConfigFileGenerator()));

        System.out.println(map);

        assertEquals(2, map.size());
        assertTrue(map.containsKey("webfront"));
        assertTrue(map.containsKey("cfront"));

        assertEquals(1, map.get("webfront").size());
        assertEquals(2, map.get("cfront").size());
        assertTrue(map.get("webfront").containsKey("arrestsmodule/google1/credentials"));
        assertTrue(map.get("cfront").containsKey("g1cfrntapp02/map/credentials"));
        assertTrue(map.get("cfront").containsKey("g1cfrntapp02/map/configuration"));

        assertEquals(1, map.get("webfront").get("arrestsmodule/google1/credentials").size());
        assertEquals(1, map.get("cfront").get("g1cfrntapp02/map/credentials").size());
        assertEquals(2, map.get("cfront").get("g1cfrntapp02/map/configuration").size());

        assertEquals("Password", map.get("webfront").get("arrestsmodule/google1/credentials").get("DBpassword"));
        assertEquals(4, map.get("cfront").get("g1cfrntapp02/map/credentials").get("dbuserlimit"));

        //  По-хорошему, здесь нужно проверять на интерфейсы List и Map, но я поленился вычислять интерфейсы, хотя это несложно...
        //  И проверил на классы-реализации. Если вдруг java, в лице ObjectMapper, "передумает" и будет использовать другие классы для реализации массива и карты,
        //  то эти тесты не отработают.
        assertEquals(ArrayList.class , map.get("cfront").get("g1cfrntapp02/map/configuration").get("timeouts").getClass());
        assertEquals(LinkedHashMap.class, map.get("cfront").get("g1cfrntapp02/map/configuration").get("type").getClass());

    }

    @Test
    void transormToJSON() {
        InputFileOneLineConfigurationEngine inputFileOneLineConfigurationEngine = Mockito.mock(InputFileOneLineConfigurationEngine.class);
        Mockito.doCallRealMethod().when(inputFileOneLineConfigurationEngine).transormToJSON(anyString(), anyString());

        assertEquals("{\"key\": \"value\"}", inputFileOneLineConfigurationEngine.transormToJSON("key", "\"value\"")); // webfront/arrestsmodule/google1/credentials/key = "value"
        assertEquals("{\"key\": 4}", inputFileOneLineConfigurationEngine.transormToJSON("key", "4")); // webfront/arrestsmodule/google1/credentials/key = 4
        assertEquals("{\"key\": [1 ,2, 3]}", inputFileOneLineConfigurationEngine.transormToJSON("key", "[1 ,2, 3]"));

    }



}