package transitWeatherProject.utils;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class ClasspathResources {

    private ClasspathResources() {
    }

    public static String readUtf8(String resource) throws IOException {
        try (InputStream in = ClasspathResources.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new FileNotFoundException("Missing classpath resource " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
