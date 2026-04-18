package dk.tools;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.vault.core.VaultTemplate;
import org.springframework.vault.core.VaultVersionedKeyValueOperations;
import org.springframework.vault.support.Versioned;

import java.util.Map;

/**
 * Движок для обновления ключей волта на основе предоставленной карты с информацией для обновления
 */
@Component
@RequiredArgsConstructor
class VaultUpdateEngine {

    static final Logger logger = LoggerFactory.getLogger(VaultUpdateEngine.class);

    private final Configuration configuration;

    /**
     * Запустить обновление волта
     * @param vaultTemplate Открытый волт
     * @param vaultKeyForUpdateStorage Карта с ключами и их новыми значениями, которые нужно прописать в волте. Карта категоризирована по движкам и секретам.
     */
    void run(VaultTemplate vaultTemplate, Map<String, Map<String, Map<String, Object>>> vaultKeyForUpdateStorage) {

        //  Переменная после инициализации, будет хранить объект инкапсулирующий в себе различные операции с волтом
        VaultVersionedKeyValueOperations vaultOperations;
        //  Карта для хранения ключей/значений секрета
        Map<String, Object> secretData, secretDataForUpdate;
        //  Переменная, в которой будет сохраняться факт того, была или нет обновлена вычитанная карта реального секрета
        boolean secretUpdate;
        //  Переменная, в которой будет фиксироваться факт того, будет ли создаваться новый ключ в секрете,
        //  если пользователь задал несуществующий ключ для обновления
        boolean newKeyCreate;
        //  Секрет
        Versioned<Map<String,Object>> secret;

        //  Перебираем все движки, которые фигурирует в запросе пользователя
        for (String engineName: vaultKeyForUpdateStorage.keySet()) {

            logger.debug(engineName);

            //  Инициализируем набор операций с заданным движком
            //  Предварительную проверку на наличие движка в волте не делаю. В этом нет острой необходимости, тем более
            //  что метод opsForVersionedKeyValue() никак не реагирует на имя отсутствующего движка.
            //  Однако, далее уже будет строго проверяться наличие конкретного секрета в движке, перед попыткой его(секрета) обновления. См. ниже.
            vaultOperations = vaultTemplate.opsForVersionedKeyValue(engineName);
            logger.debug(vaultOperations.toString());

            //  Перебираем все секреты внутри движка, которые фигурируют в запросе пользователя
            for (String secretName: vaultKeyForUpdateStorage.get(engineName).keySet()) {

                logger.debug(secretName);

                //  Вычитываем секрет из волта
                //  Если такого секрета не существует на волте, сообщаем об этом пользователю и идем на вычитку
                //  следующего секрета, который задал пользователь в своей конфигурации.
                if ( (secret = vaultOperations.get(secretName)) == null ) {
                    logger.warn(engineName + "/" + secretName + ": secret is not exist");
                    continue;
                }
                //  Вычитываем данные из секрета
                //  В случае, если вычитка не удалась, сообщаем об этом пользователю и идем на вычитку
                //  следующего секрета, который задал пользователь в своей конфигурации.
                if ( (secretData = secret.getData()) == null ) {
                    logger.warn(engineName + "/" + secretName + ": secret data is deleted or destroyed");
                    continue;
                }
                logger.debug(secretData.toString());

                //  *** Начало обновления карты секрета ***
                //  Допущение на старте: обновления вычитанной карты секрета не было
                secretUpdate = false;

                //  Устанавливаем ссылку на карту с ключами/значениями, которые задал пользователь для изменения в данном секрете
                secretDataForUpdate = vaultKeyForUpdateStorage.get(engineName).get(secretName);
                logger.debug(secretDataForUpdate.toString());

                //  Перебираем все ключи, которые задал пользователь для изменения в текущем секрете
                for (String key: secretDataForUpdate.keySet()) {

                    logger.debug(key);

                    //  Начальное допущение: в случае, если пользователь задал несуществующий ключ для обновления, новый ключ в секрете создаваться не будет
                    newKeyCreate = false;

                    //  Особенность метода put(key, value) для карты в том, что если ключ в карте существует, в нем будет
                    //  прописано(обновлено) передаваемое в метод значение, а если ключа нет, то он будет создан.
                    //  Именно поэтому, в программе введен параметр конфигурации, который регулируерт эту ситуацию: CREATE_NOT_EXIST_KEY.

                    //  Если в секрете волта отсутствует ключ для обновления, который задал пользователь и
                    //  конфигурация программы запрещает создание нового ключа, то переходим к анализу
                    //  следующего ключа.
                    if (secretData.containsKey(key) == false) {
                        if (configuration.CREATE_NOT_EXIST_KEY == false) {
                            logger.warn("key not exist: " + engineName + "/" + secretName + "/" + key + ": key is not exist. The module configuration does not allow the creation of new keys.");
                            continue;
                        } else {
                            //  Взводим флаг, сигнализирующий о том, что при записи в карту, несуществующий ключ, который задал пользователь, будет создан.
                            //  Флаг будет использоваться ниже исключательно для правильного, с точки зрения смысла, логирования
                            newKeyCreate = true;
                        }
                    }

                    //  Обновляем, в вычитанной из волта карте, значения ключа. Новое значение было задано в конфигурации пользователя.
                    secretData.put(key, secretDataForUpdate.get(key));
                    if (newKeyCreate == false) {
                        logger.info("updated: " + engineName + "/" + secretName + "/" + key);
                    } else {
                        logger.info("created: " + engineName + "/" + secretName + "/" + key);
                    }

                    //  Фиксируем факт того, что вычитанная из волта карта была обновлена и, поэтому, по выходу из цикла
                    //  ее нужно будет обязательно протолкнуть в волт.
                    if (secretUpdate == false) secretUpdate = true;

                }
                // *** Конец обновления карты секрета ***


                //  Толкаем карту в реальный волт, но только в том случае, если карта была изменена
                if (secretUpdate) {
                    if (configuration.TESTMODE == false) {
                        vaultOperations.put(secretName, secretData);
                        logger.info("saved: " + engineName + "/" + secretName + ": updated secret is saved in the vault");
                    } else {
                        logger.info("TEST MODE: changes is not saved in vault");
                    }
                }

            }

        }
    }

}
