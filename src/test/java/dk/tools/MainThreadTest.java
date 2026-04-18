package dk.tools;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.vault.client.VaultEndpoint;

import java.net.URI;
import java.util.ArrayList;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class MainThreadTest {


    String generateJSON() {
        return String.join("\n",
                "{",
                    "\"key\": {",
                        "\"keystr\": \"value2\",",
                        "\"keyint\": 4,",
                        "\"keyarr\": [0, 1, 2]",
                    "}",
                "}"
                );
    }


    @Test
    void testObjectMapper() throws JsonProcessingException {

        Map<String, Object> map;

        ObjectMapper mapper = new ObjectMapper();
        map = mapper.readValue("{\"key\": \"value\"}", Map.class);    // "key": "value"
        assertEquals(1, map.size());
        assertEquals("value", map.get("key"));
        assertEquals(String.class, map.get("key").getClass());

        map = mapper.readValue("{\"key\": 4}", Map.class);    // "key": 4
        assertEquals(4, map.get("key"));
        assertEquals(Integer.class, map.get("key").getClass());

        map = mapper.readValue("{\"key\": 10.5}", Map.class);    // "key": 10.5
        assertEquals(10.5d, map.get("key"));
        assertEquals(Double.class, map.get("key").getClass());

        System.out.println(generateJSON());
        map = mapper.readValue(generateJSON(), Map.class);
        assertEquals(1, map.size());
        assertEquals(3, ((Map<String, Object>)map.get("key")).size());
        assertEquals(Integer.class, ((Map<String, Object>)map.get("key")).get("keyint").getClass());
        assertEquals(String.class, ((Map<String, Object>)map.get("key")).get("keystr").getClass());

        System.out.println(((Map<String, Object>)map.get("key")).get("keyarr").getClass());     //  ArrayList
        assertEquals(Integer.class, ((ArrayList<Object>)((Map<String, Object>)map.get("key")).get("keyarr")).get(1).getClass() );
        assertEquals(1, ((ArrayList<Object>)((Map<String, Object>)map.get("key")).get("keyarr")).get(1));

    }

    @Test
    void testVaultEndpoint() {

        String address;
        VaultEndpoint vaultEndpoint;

        address = "https://vault.apps.core.google1.sense.bank.int/";
        vaultEndpoint = VaultEndpoint.from(URI.create(address));
        assertEquals("https", vaultEndpoint.getScheme());
        assertEquals("vault.apps.core.google1.sense.bank.int", vaultEndpoint.getHost());
        assertEquals(443, vaultEndpoint.getPort());
        assertEquals("v1", vaultEndpoint.getPath());

        address = "https://vault.apps.core.google1.sense.bank.int:8443";
        vaultEndpoint = VaultEndpoint.from(URI.create(address));
        assertEquals("https", vaultEndpoint.getScheme());
        assertEquals("vault.apps.core.google1.sense.bank.int", vaultEndpoint.getHost());
        assertEquals(8443, vaultEndpoint.getPort());
        assertEquals("v1", vaultEndpoint.getPath());

        address = "http://vault.apps.core.google1.sense.bank.int";
        vaultEndpoint = VaultEndpoint.from(URI.create(address));
        assertEquals("http", vaultEndpoint.getScheme());
        assertEquals("vault.apps.core.google1.sense.bank.int", vaultEndpoint.getHost());
        assertEquals(80, vaultEndpoint.getPort());
        assertEquals("v1", vaultEndpoint.getPath());

    }

}
