package dk.tools;

import lombok.Getter;
import org.springframework.stereotype.Component;

@Component
class Configuration {
    //  Создавать или нет ключ, который не существовал до этого в секрете
    boolean CREATE_NOT_EXIST_KEY = false;
    //  Тестовый режим: выполняется вся логика алгоритма, кроме записи в волт
    boolean TESTMODE = false;
}
