package transitWeatherProject.utils;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class ClasspathResources {

    private ClasspathResources() {
    }

    public static String readUtf8(String resource) throws IOException {
        Preconditions.checkNotNull(resource, "ClasspathResources.readUtf8: resource must not be null");
        try (InputStream in = ClasspathResources.class.getResourceAsStream(resource)) {
            Preconditions.checkArgument(in != null, "ClasspathResources.readUtf8: resource must exist");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
