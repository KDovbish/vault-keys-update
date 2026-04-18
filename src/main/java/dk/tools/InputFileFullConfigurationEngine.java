package dk.tools;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.util.BufferedReaderFileWithComments;
import dk.util.HelpService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * Реализация движка для парсинга содержимого конфигурационного файла, которое может включать в себя как однострочные конфигурации,
 * так и JSON-описания секретов.
 */
@Component
@Primary
@RequiredArgsConstructor
public class InputFileFullConfigurationEngine implements InputFileEngine {

    static final Logger logger = LoggerFactory.getLogger(InputFileFullConfigurationEngine.class);

    private final HelpService helpService;
    private final ObjectMapper objectMapper;


    //  Разделитель ключа и значения для однострочной конфигурации
    private final char KEYVALUE_SEPERATOR = '=';
    //  Разделитель в волтовых путях
    private final char PATH_SEPERATOR = '/';


    //  Карта, в которой будут накапливаться распарсенные ключи/значения в разрезе движков и секретов
    /*private*/ Map<String, Map<String, Map<String, Object>>> vaultKeyForUpdateStorage = new HashMap<>();


    //  Регулярное выражение описывающее метку(признак, префикс) однострочной конфигурации
    //  "set ..."
    private final String ONE_LINE_CONFIGURATION_LABEL = "^\\s*(?i:set)\\s+";
    //  Регулярное выражение, описывающее строку с однострочной конфигурацией
    //  set webfront/arrestsmodule/configuration/user = "admin"
    private final String ONE_LINE_CONFIGURATION_REGEX = ONE_LINE_CONFIGURATION_LABEL + "[a-zA-Z0-9_-]+" + String.valueOf(PATH_SEPERATOR) +
            "([a-zA-Z0-9_-]+" + String.valueOf(PATH_SEPERATOR) + ")+[a-zA-Z0-9_-]+\\s*" + String.valueOf(KEYVALUE_SEPERATOR) + "\\s*.+\\s*";


    //  Регулярное выражение описывающее метку(признак, префикс) конфигурации через описание секрета
    //  "secret ..."
    private final String SECRET_DESCRIPTION_CONFIGURATION_LABEL = "^\\s*(?i:secret)\\s+";
    //  Регулярное выражение, описывающее секрет, после которого должен идти стандартный JSON с ключами/значениями
    //  secret webfront/arrestsmodule/configuration
    //  {
    //     "user": "admin"
    //  }
    private final String SECRET_DESCRIPTION_CONFIGURATION_REGEX = SECRET_DESCRIPTION_CONFIGURATION_LABEL + "[a-zA-Z0-9_-]+" + String.valueOf(PATH_SEPERATOR) +
            "([a-zA-Z0-9_-]+" + String.valueOf(PATH_SEPERATOR) + ")*[a-zA-Z0-9_-]+\\s*";


    //  *** ВНУТРЕННИЕ ПЕРЕМЕННЫЕ ЦИКЛА ЧТЕНИЯ/АНАЛИЗА КОНФИГУРАЦИОННОГО ФАЙЛА ***

    /**  Объект для вычитки ключевых строк текстового файла */
    /*private*/ BufferedReaderFileWithComments file;
    /**  Очередная вычитанная строка */
    /*private*/ String line;


    @Override
    public Map<String, Map<String, Map<String, Object>>> read_and_parse(String fileName) throws IOException {
        return read_and_parse(new FileReader(fileName));
    }

    @Override
    public Map<String, Map<String, Map<String, Object>>> read_and_parse(Reader reader) throws IOException {

        file = new BufferedReaderFileWithComments(reader);
        vaultKeyForUpdateStorage.clear();

        if ( (line = file.readLine()) != null ) {

            //  Нужно ли читать очередную(следующую) строку?
            //  Вспомогательная переменная для реализации логики чтения и анализа строк конфигурационного файла. Ее введение связано с тем,
            //  что после вычитки JSON, который идет после определения имени секрета, всегда будет вычитана одна "лишняя" строка, которая прерывает
            //  сам процесс дальнейшей вычитки JSON. Но эту строку ведь тоже нужно проанализировать, прогнать полностью по всему телу цикла анализа.
            //  Альтернативный вариант: реализация логики с файлом произвольного доступа, что мне делать совсем не хочется.
            //  Инициализация фиктивна - дань java: до момента анализа этого флага он всегда будет иницилизирован.
            boolean nextLineReadNeed = true;

            do {

                if (line.matches(ONE_LINE_CONFIGURATION_REGEX)) {

                    // Вычитанная строка подпадает под шаблон однострочной конфигурации: set engine/secret/key = value
                    // Парсим и сохраняем распарсенное в карте vaultKeyForUpdateStorage
                    oneLineConfigurationParse();
                    //  Дальше нужно читать следующую строку...
                    nextLineReadNeed = true;

                } else {
                    if (line.matches(SECRET_DESCRIPTION_CONFIGURATION_REGEX)) {

                        //  Вычитанная строка подпадает под шаблон описания секрета: secret engine/secret
                        //  Парсим и сохраняем распарсенное в карте vaultKeyForUpdateStorage
                        secretConfigurationParse();
                        //  После отработки предыдущего метода, "очередная" строка уже вычитана. Нужно ее тоже проанализировать.
                        //  Поэтому, новую строку пока вычитывать не нужно.
                        nextLineReadNeed = false;

                    } else {

                        //  Делаем вывод: вычитанная строка не подпадает ни под один из ключевых шаблонов. Т.е. это
                        //  какой то мусор. Возможно пользователь прописал в конфигурациооном файле что то некорректное.
                        //  Сообщаем алгоритму, что дальше нужно читать следующую строку.
                        nextLineReadNeed = true;
                    }
                }

                if (nextLineReadNeed) {
                    line = file.readLine();
                }

            } while (line != null);
        }

        return vaultKeyForUpdateStorage;
    }


    /**
     * Обработка строки однострочной конфигурации
     * <p>
     * Метод обрабатывает строку, которая была сохранена в процессе чтения файла во внутренней переменной класса - {@link #line}. Подразумевается, что данный метод может
     * вызываться <b>исключительно</b> когда строка, хранящаяся в {@link #line}, соответствует шаблону однострочной конфигурации - регулярному
     * выражению {@link #ONE_LINE_CONFIGURATION_REGEX}.
     * <p>
     * В случае, если по каким-либо причинам происходит сбой в работе метода
     * {@link com.fasterxml.jackson.databind.ObjectMapper#readValue(String, Class)}, т.е. будут обнаружены проблемы распознавания JSON,
     * который я формирую из ключа и значения, то пользователю будет выдано в лог оповещение об этой ситуации.
     */
    /* private */ void oneLineConfigurationParse() {

        int keyvalueSeperatorPosition;
        String key, secretValue;
        int firstPathSeparatorPos, lastPathSeparatorPos;
        String engineName, secretName, secretKeyName;
        Map<String, Object> secretContentForUpdate;                 //  Карта со всеми ключами и их значениями, которые нужно будет обновить в секрете
        Map<String, Map<String, Object>> engineSecretListForUpdate; //  Карта с именами секретов в качестве ключей и картой ключей и значений, которые нужно обновить

        //  Убираем из вычитанной строки метку однострочной конфигурации set.
        //  Проверки на успешность выполнения split() будут излишни. Данная операция всегда должна быть успешной, вследствие того, что вызов
        //  метода oneLineConfigurationParse() возможен исключительно после проверки вычитанной строки на регулярное выражение для однострочной конфигурации.
        //  Т.е. подстрока соответствующая регулярному выражению ONE_LINE_CONFIGURATION_LABEL всегда будет существовать в вычитанной строке.
        line = line.split(ONE_LINE_CONFIGURATION_LABEL)[1];

        //  Строки однострочной конфигурации попадают в этот метод только вследствии того, что были отфильтрованы
        //  регулярным выражением ONE_LINE_CONFIGURATION_REGEX. А это регулярное выражение подразумевает наличие
        //  в строке символа KEYVALUE_SEPERATOR. По крайней мере, так должно быть.
        //  Поэтому, остается просто найти позицию символа KEYVALUE_SEPERATOR, проверка же успешности выполнения операции поиска
        //  будет излешней.
        keyvalueSeperatorPosition = line.indexOf(String.valueOf(KEYVALUE_SEPERATOR));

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

            //  Я доверяюсь распознаванию типов в JSON методу objectMapper.readValue().
            //  Я должен предусмотреть возможность возникнования проблемы при распознавании JSON, того JSON, который я формирую на основе ключа/значения.
            //  Если проблема при распознавании JSON будет обнаружена(сработает исключение JsonProcessingException), то нужно уведомить
            //  пользователя с каким ключом/значением обнаружена проблема.
            try {

                if (vaultKeyForUpdateStorage.containsKey(engineName) == false) {

                    //  В наполняемом хранилище нет ни одной записи по данному движку

                    //  Формируется карта с содержимым секрета для изменения
                    //  Благодаря использованию ObjectMapper, значения, которые пишуться в карту, будут представленны
                    //  как корректные java-типы исходя из синтаксиса JSON
                    secretContentForUpdate = objectMapper.readValue(transormToJSON(secretKeyName, secretValue), Map.class);
                    //  Формируется карта, в которой будут храниться все секреты движка.
                    //  Сейчас туда добавляем только рассматриваемый секрет и в качестве ключа будет карта с тем, что нужно поменять в этом секрете.
                    engineSecretListForUpdate = new HashMap<>();
                    engineSecretListForUpdate.put(secretName, secretContentForUpdate);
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
                        secretContentForUpdate.putAll(objectMapper.readValue(transormToJSON(secretKeyName, secretValue), Map.class));

                    }
                }


            } catch (JsonProcessingException ex) {
                //  Логирование для пользователя ошибки парсинга такого то ключа
                logger.warn("Key parsing problem: " + key);
            }


        }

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


    /**
     * Метод для обработки конфигурации, которая задана через описаниее секрета
     * <p>
     * Вызов данного метода идет немедленно после того как очередная вычитанная в переменную {@link #line} строка была распознана как
     * описание секрета(подпадает под регулярное выражение {@link #SECRET_DESCRIPTION_CONFIGURATION_REGEX}). Файловый указатель
     * указывает на следующую строку после описания секрета. Метод вычитывает содержимое секрета, которое должно идти после
     * вычитанного описания секрета и преобразовует его в карту.
     * <p>
     * Для преобразования вычитанного JSON-содержимого секрета в карту, используется метод {@link com.fasterxml.jackson.databind.ObjectMapper#readValue(String, Class) ObjectMapper.readValue()}.
     * В случае если у этого метода возникнут какие-либо проблемы с разбором JSON, пользователю будут выдано соответствующее оповещение в логе.
     * <p>
     * Внимание! Не забываем, что после завершения работы этого метода, новую строку для анализа вычитывать не следует, она уже вычитана.
     * <p>
     * В качестве входа метод использует:<br>
     * {@link #line} - последняя вычитанная строка<br>
     * {@link #file} - файл из которого идет вычитка строк<br>
     * На выходе:<br>
     * Распознанный секрет размещается в хранилище {@link #vaultKeyForUpdateStorage}
     * @throws IOException Ошибки ввода/вывода при чтении текстовых потоков.
     */
    void secretConfigurationParse() throws IOException {

        //  Вход в этот метод был осуществлен исключительно по той причине, что была вычитана и распознана строка
        //  описывающая секрет. Теперь нужно вычитать сам JSON-секрета, который должен находиться дальше.

        //  Убираем подстроку "secret ..." из вычитанной строки, оставляя только полное имя секрета
        String secretNameFullPath = line.split(SECRET_DESCRIPTION_CONFIGURATION_LABEL)[1];

        //  Позиция первого разделителя
        int pathSeparatorPos = secretNameFullPath.indexOf(PATH_SEPERATOR);

        //  Получаем имя движка и имя секрета. До первого разделителя - имя движка, все остальное после - имя секрета
        String engineName = secretNameFullPath.substring(0, pathSeparatorPos).trim();
        String secretName = secretNameFullPath.substring(pathSeparatorPos + 1).trim();

        //  Вычитываем JSON содержимого секрета. Критерием того, что JSON вычитан, будет то, что очередная вычитанная строка
        //  соответствует одному из двух возможных шаблонов конфигураций
        String collectedString = "";
        while ( (line = file.readLine()) != null ) {
            //  Если очередная вычитанная строка - это любая из возможных конфигураций, то покидаем цикл:
            //  теоретически JSON был вычитан.
            if (line.matches(ONE_LINE_CONFIGURATION_REGEX) || line.matches(SECRET_DESCRIPTION_CONFIGURATION_REGEX)) {
                break;
            }
            collectedString = collectedString + " " + line;
        }

        //  Распознавание и сохранение вычитанного JSON в карту (т.е. десериализация). Сохранение полученной карты в хранилище.
        //  При возникновении проблем распознавания(десериализации) JSON, этот фаrт будет залогирован для пользователя.
        //  Для этого и используется блок try/catch с перехватом исключения JsonProcessingException
        try {

            //  Делается попытка преобразовать собранную строку в JSON
            Map<String, Object> deserializedJSON = objectMapper.readValue(collectedString, Map.class);

            if (vaultKeyForUpdateStorage.containsKey(engineName) == false) {

                //  Секрета в хранилище еще пока нет

                //  Создается карта "Имя Секрета" - "Карта содержимого секрета"
                Map<String, Map<String, Object>> engineSecretListForUpdate = new HashMap<>();
                //  В созданную карту добавляется секрет и его содержимое, которые были вычитаны
                engineSecretListForUpdate.put(secretName, deserializedJSON);
                //  В хранилище добавляется сопоставление "Имя вычитнного движка" - "Карта с секретами"
                vaultKeyForUpdateStorage.put(engineName, engineSecretListForUpdate);

            } else {

                if (vaultKeyForUpdateStorage.get(engineName).containsKey(secretName) == false) {

                    //  В карте секретов, которая сопоставлена рассматриваемому движку(engineName) нет секрета с заданным именем(secretName)

                    //  Добавляем в карту секретов новое имя секрета(это ключ) и карту содержимого этого секрета(это значение)
                    vaultKeyForUpdateStorage.get(engineName).put(secretName, deserializedJSON);
                } else {

                    //  В карте секретов, которая сопоставлена рассматриваемому движку(engineName) уже есть секрета с заданным именем(secretName)

                    //  Вычитывается карта текущего содержимого секрета
                    Map<String, Object> secretContentForUpdate = vaultKeyForUpdateStorage.get(engineName).get(secretName);
                    //  В вычитанную карту добавляются новые сопоставления. Естественно, для дублирующей ключей значения перезаписываются.
                    secretContentForUpdate.putAll(deserializedJSON);
                }

            }


        } catch (JsonProcessingException ex) {
            //  Уведомления пользователя о проблемах распознавания JSON с описанием секрета
            logger.warn("Secret parsing problem: " + secretNameFullPath.trim());
        }

    }


}
