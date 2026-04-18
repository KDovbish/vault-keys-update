package dk.tools;

import java.io.IOException;
import java.io.Reader;
import java.util.Map;

/**
 * Интерфейс для движка, который парсит в карту содержимое файла с описаниями волтовых ключей и их значений.
 * <p>
 *     Тип карты, в которой будут сохранены после парсинга, ключи/значения:<br>
 *     Map&lt;String, Map&lt;String, Map&lt;String, Object&gt;&gt;&gt;
 * <p>
 *     Данная карта представляет собой три карты, вложенные в друг друга:
 *     <ul>
 *         <li>Самая внешняя карта - Карта с движками: engine - Карта с секретами</li>
 *         <li>Карта с секретами: secret - Карта с содержимым секрета</li>
 *         <li>Карта с содержимым секрета: key - value</li>
 *     </ul>
 */
public interface InputFileEngine {

    /**
     * Прочитать файл, распарсить строки в описания ключей и их значений.
     * <p>
     *     Удобный метод, если используется именно файл, как источник данных, как источник символьного потока.
     * </p>
     * @param fileName Имя файла
     * @return Карта с распрсенными описаниями ключей/значений в разрезе engine/secret
     * @throws IOException Отсутствие файла, любые ошибки ввода/вывода при чтении файла
     */
    Map<String, Map<String, Map<String, Object>>> read_and_parse(String fileName) throws IOException;

    /**
     * Прочитать сивольный поток, распарсить строки в описания ключей и их значений.
     * @param reader Объект любого класса, который наследуется от Reader - "интерфейса"(реально, абстрактного класса) для чтения символьных потоков.
     * @return Карта с распрсенными описаниями ключей/значений в разрезе engine/secret
     * @throws IOException Отсутствие файла, любые ошибки ввода/вывода при чтении файла
     */
    Map<String, Map<String, Map<String, Object>>> read_and_parse(Reader reader) throws IOException;

}
