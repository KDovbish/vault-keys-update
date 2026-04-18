package dk.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.util.BufferedReaderFileWithComments;
import dk.util.HelpService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * Реализация движка для парсинга содержимого конфигурационного файла с однострочным описанием волтовых ключей/значений.
 * <p>
 *     Структура строки конфигурационного файла:<br>
 *     &lt;engine&gt;/&lt;secret&gt;/&lt;key&gt; = &lt;value&gt;<br>
 *     <ul>
 *         <li>engine - движок волта</li>
 *         <li>secret - путь к секрету</li>
 *         <li>key - ключ в секрете, значение которого планирутся обновить</li>
 *         <li>value - новое значение ключа</li>
 *     </ul>
 */
@Component
@RequiredArgsConstructor
class InputFileOneLineConfigurationEngine implements InputFileEngine {

    private final HelpService helpService;
    private final ObjectMapper objectMapper;

    private char KEYVALUE_SEPERATOR = '=';
    private char PATH_SEPERATOR = '/';

    /**
     * Задать разделитель между ключом и его значением для случаев, когда не используются стандарты типа JSON
     * @param seperator Символ разделителя
     * @return Предполагается, что this
     */
    InputFileEngine setKeyValueSeperator(char seperator) {
        KEYVALUE_SEPERATOR = seperator;
        return this;
    }

    /**
     * Задать разделитель для волтовых путей
     * @param seperator Символ разделителя
     * @return Предполагается, что this
     */
    InputFileEngine setPathSeperator(char seperator) {
        PATH_SEPERATOR = seperator;
        return this;
    }


    @Override
    public Map<String, Map<String, Map<String, Object>>> read_and_parse(String fileName) throws IOException {
        return read_and_parse(new FileReader(fileName));
    }



    @Override
    public Map<String, Map<String, Map<String, Object>>> read_and_parse(Reader reader) throws IOException {

        BufferedReaderFileWithComments configFile = new BufferedReaderFileWithComments(reader);

        //  Создаем пустую карту, в которую будем сохранять результат разбора конфиугурационного файла и
        //  которую отдадим на выход метода
        Map<String, Map<String, Map<String, Object>>> vaultKeyForUpdateStorage = new HashMap<>();

        //  Временные переменные, используемые в цикле ниже
        String line;
        int keyvalueSeperatorPosition;
        String key, secretValue;
        String engineName, secretName, secretKeyName;
        int firstPathSeparatorPos, lastPathSeparatorPos;
        Map<String, Object> secretContentForUpdate;                 //  Карта со всеми ключами и их значениями, которые нужно будет обновить в секрете
        Map<String, Map<String, Object>> engineSecretListForUpdate; //  Карта с именами секретов в качестве ключей и картой ключей и значений, которые нужно обновить
        while ( (line = configFile.readLine()) != null) {

            //  Если в вычитанной строке присутствует разделитель ключа и значения...
            if ( (keyvalueSeperatorPosition = line.indexOf(String.valueOf(KEYVALUE_SEPERATOR))) != -1 ) {

                //  Ключ - полный путь к ключу секрета, значение которого планируется поменять
                key = line.substring(0, keyvalueSeperatorPosition).trim();
                //  Значение - новое значение ключа секрета
                secretValue = line.substring(keyvalueSeperatorPosition + 1).trim();

                //  Такая структура полного пути к ключю секрета: engine/secret/key
                //  В данном случае, вычитанный из файла конфигурации ключ - это путь к секрету. Правильный путь будет
                //  вмещать в себя и движок и секрет и ключ секрета. В этом случае, количество разделителей в пути должно быть
                //  как минимум два.
                //  Проверяем, корректно ли задан путь к секрету...
                if (helpService.howmanyCharOccur(key, PATH_SEPERATOR) >= 2) {

                    //  Первая и последняя позиции разделителей в пути секрета
                    firstPathSeparatorPos = key.indexOf(PATH_SEPERATOR);
                    lastPathSeparatorPos = key.lastIndexOf(PATH_SEPERATOR);

                    //  Выуживаем из строки ключа имя движка, имя секрета, имя ключа в секрете
                    engineName = key.substring(0, firstPathSeparatorPos);
                    secretName = key.substring(firstPathSeparatorPos + 1, lastPathSeparatorPos);
                    secretKeyName = key.substring(lastPathSeparatorPos + 1);

                    if (vaultKeyForUpdateStorage.containsKey(engineName) == false) {

                        //  В наполняемом хранилище нет ни одной записи по данному движку

                        //  Формируется карта с содержимым секрета для изменения
                        //  Благодаря использованию ObjectMapper, значения, которые пишуться в карту, будут представленны
                        //  как корректные java-типы исходя из синтаксиса JSON
                        secretContentForUpdate = objectMapper.readValue(transormToJSON(secretKeyName, secretValue), Map.class);
                        //  Формируется карта, в которой будут храниться все секреты движка.
                        //  Сейчас туда добавляем только рассматриваемый секрет и в качестве ключа будет карта с тем, что нужно поменять в этом секрете.
                        engineSecretListForUpdate = new HashMap<>(); engineSecretListForUpdate.put(secretName, secretContentForUpdate);
                        //  Сохраняем в хранилище информацию о движке со списком его секретов, в которых планируется произвести изменения.
                        vaultKeyForUpdateStorage.put(engineName, engineSecretListForUpdate);
                    } else {

                        //  В хранилище уже есть запись по данному движку

                        //  Извлекаем из хранилища все секреты, завязанные за рассматриваемым движком
                        engineSecretListForUpdate = vaultKeyForUpdateStorage.get(engineName);
                        if (engineSecretListForUpdate.containsKey(secretName) == false) {

                            //  Среди секретов движка нет рассматриваемого секрета

                            //  Формируется карта с содержимым секрета для изменения
                            secretContentForUpdate = objectMapper.readValue(transormToJSON(secretKeyName, secretValue), Map.class);
                            //  Секрет добавляется в список секретов движка
                            engineSecretListForUpdate.put(secretName, secretContentForUpdate);
                        } else {

                            //  Такой секрет уже есть в списке заданного движка

                            //  Получаем карту, в которой собираются все ключи/значения, которые нужно поменять в этом секрете
                            secretContentForUpdate = engineSecretListForUpdate.get(secretName);
                            //  Добавляем новый ключ, значение которого нужно будет поменять
                            //  Внимание! Если вдруг пользователь протупил и прописал в конфигурационном файле два одинаковых ключа для изменения,
                            //  то будет изменен только последний: карта не может хранить двух одинаковых ключей, при попытке добавления значение
                            //  соответствующего ключа будет перезаписано.
                            secretContentForUpdate.putAll( objectMapper.readValue(transormToJSON(secretKeyName, secretValue), Map.class) );

                        }

                    }

                }
            }

        }

        return vaultKeyForUpdateStorage;
    }

    /**
     * Преобразовать ключ и значение вычитанные из однострочного варианта конфигурации в правильную JSON-строку
     * @param key Ключ
     * @param value Значение
     * @return JSON-строка из ключа и значения
     * <p>
     *     <b>Пример</b><br>
     *     В конфигурационном файле задана строка подобного вида:<br>
     *     webfront/arrestsmodule/google1/configuration/dbuser = "user"<br>
     *     Ключ и значение из этой строки, переданные в данный метод, будут преобразованы в...<br>
     *     {"dbuser": "user"}
     *     <p>
     *     Другие примеры преобразования:<br>
     *     webfront/arrestsmodule/google1/configuration/limit = 4<br>
     *     {"limit": 4}<br>
     *     webfront/arrestsmodule/google1/configuration/types = [1, 2, 3, 4]<br>
     *     {"types": [1, 2, 3, 4]}
     *
     */
    String transormToJSON(String key, String value) {
        return "{\"" + key + "\": " + value + "}";
    }


}
